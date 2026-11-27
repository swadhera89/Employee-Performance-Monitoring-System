package com.example.data.repository

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.data.model.AccountStatus
import com.example.data.model.Employee
import com.example.data.model.UserAccount
import com.example.data.model.UserRole
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

object AuthHelper {
    private const val TAG = "Auth"
    private val BOOTSTRAPPED_ADMIN_EMAILS = setOf(
        "it.helpdesk@nationalindustries.in",
        "hrm-u3@nationalindustries.in"
    )

    fun authStateFlow(auth: FirebaseAuth = Firebase.auth): Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser)
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    fun attemptAutoSignIn(
        context: Context,
        credentialManager: CredentialManager,
        onAuthSuccess: () -> Unit,
        onUnauthenticated: () -> Unit,
        scope: CoroutineScope
    ) {
        if (Firebase.auth.currentUser != null) {
            onAuthSuccess()
            return
        }
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            onUnauthenticated()
            return
        }
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()
        scope.launch {
            try {
                val cred = credentialManager.getCredential(context, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                    onAuthSuccess()
                } else {
                    onUnauthenticated()
                }
            } catch (_: Exception) {
                onUnauthenticated()
            }
        }
    }

    fun onGoogleSignInClicked(
        context: Context,
        credentialManager: CredentialManager,
        onAuthSuccess: () -> Unit,
        onAuthError: (String) -> Unit,
        scope: CoroutineScope,
        onAuthCancelled: () -> Unit = {}
    ) {
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            onAuthError("Google Sign-In configuration missing: default_web_client_id not found")
            return
        }
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()
        scope.launch {
            try {
                val activityContext = context as? Activity ?: context
                val cred = credentialManager.getCredential(activityContext, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                    onAuthSuccess()
                } else {
                    onAuthError("Unexpected credential type received")
                }
            } catch (e: GetCredentialCancellationException) {
                Log.w(TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
                onAuthCancelled()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Google Sign-In failed", e)
                onAuthError(e.localizedMessage ?: "Sign in failed")
            }
        }
    }

    fun signOut(
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onBeforeSignOut: suspend () -> Unit = {},
        onSignOutComplete: () -> Unit = {}
    ) {
        scope.launch {
            withContext(NonCancellable) {
                try {
                    onBeforeSignOut()
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to clear credential state: ${e.message}")
                } finally {
                    Firebase.auth.signOut()
                    onSignOutComplete()
                }
            }
        }
    }

    suspend fun ensureUserProfileProvisioned(db: FirebaseFirestore): Result<UserAccount> {
        val authUser = Firebase.auth.currentUser
            ?: return Result.failure(IllegalStateException("Not authenticated"))
        if (!authUser.isEmailVerified) {
            try {
                authUser.reload().await()
            } catch (_: Exception) {
                // Continue with cached user state if offline
            }
        }
        val uid = authUser.uid
        val email = (
            authUser.email?.takeIf { it.isNotBlank() }
                ?: authUser.providerData.firstOrNull { !it.email.isNullOrBlank() }?.email
                ?: ""
            ).trim()
        val normalizedEmail = email.lowercase()
        val displayName = authUser.displayName?.takeIf { it.isNotBlank() }
            ?: email.substringBefore("@").ifBlank { "NI Staff" }
        val userPath = "users/$uid"

        val isBootstrappedSuperAdmin = authUser.isEmailVerified &&
            normalizedEmail in BOOTSTRAPPED_ADMIN_EMAILS

        return try {
            val userDoc = db.collection("users").document(uid).get().await()
            if (userDoc.exists()) {
                val existing = userDoc.toObject(
                    UserAccount::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (existing != null) {
                    val needsRoleUpgrade = isBootstrappedSuperAdmin &&
                        (existing.role != UserRole.SUPER_ADMIN.name || existing.accountStatus != AccountStatus.ACTIVE.name)
                    val resolvedExisting = if (needsRoleUpgrade) {
                        val empCodeUpdate = existing.employeeId.ifBlank { "NI000" }
                        val resolvedDeptId = if (existing.departmentId.isBlank() || existing.departmentId == "sales") {
                            "admin"
                        } else {
                            existing.departmentId
                        }
                        val resolvedDeptName = if (resolvedDeptId == "admin") {
                            "Administration"
                        } else {
                            existing.departmentName.ifBlank { "Administration" }
                        }
                        db.collection("users").document(uid).update(
                            mapOf(
                                "role" to UserRole.SUPER_ADMIN.name,
                                "accountStatus" to AccountStatus.ACTIVE.name,
                                "employeeId" to empCodeUpdate,
                                "departmentId" to resolvedDeptId,
                                "departmentName" to resolvedDeptName,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                        existing.copy(
                            role = UserRole.SUPER_ADMIN.name,
                            accountStatus = AccountStatus.ACTIVE.name,
                            employeeId = empCodeUpdate,
                            departmentId = resolvedDeptId,
                            departmentName = resolvedDeptName
                        )
                    } else {
                        existing
                    }

                    if (isBootstrappedSuperAdmin) {
                        promoteEmployeeDocsForUser(db, uid, email, normalizedEmail)
                    } else {
                        linkMatchingEmployeeIfNeeded(db, uid, email, normalizedEmail)
                    }

                    if (isBootstrappedSuperAdmin || resolvedExisting.role == UserRole.SUPER_ADMIN.name) {
                        syncBootstrappedSuperAdmins(db, uid)
                    }
                    return Result.success(resolvedExisting)
                }
            }

            // Check if an Employee Master entry was pre-created for this verified email
            var matchedEmployeeDoc: DocumentSnapshot? = null
            var matchedEmployee: Employee? = null
            if (email.isNotBlank() && authUser.isEmailVerified) {
                matchedEmployeeDoc = findEmployeeDocByEmail(db, email, normalizedEmail)
                matchedEmployee = matchedEmployeeDoc?.toObject(
                    Employee::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }

            val assignedRole = if (isBootstrappedSuperAdmin) {
                UserRole.SUPER_ADMIN.name
            } else {
                matchedEmployee?.role?.takeIf {
                    it in setOf(UserRole.SUPER_ADMIN.name, UserRole.DEPARTMENT_ADMIN.name, UserRole.EMPLOYEE.name)
                } ?: UserRole.EMPLOYEE.name
            }
            val empCode = matchedEmployee?.employeeCode
                ?: if (isBootstrappedSuperAdmin) "NI000" else "NI-${uid.take(6).uppercase()}"
            val deptId = if (isBootstrappedSuperAdmin && (matchedEmployee == null || matchedEmployee.departmentId.isBlank() || matchedEmployee.departmentId == "sales")) {
                "admin"
            } else {
                matchedEmployee?.departmentId ?: "sales"
            }
            val deptName = if (deptId == "admin") {
                "Administration"
            } else {
                matchedEmployee?.departmentName ?: "Sales"
            }

            val account = UserAccount(
                uid = uid,
                email = email,
                displayName = matchedEmployee?.name ?: displayName,
                role = assignedRole,
                employeeId = empCode,
                departmentId = deptId,
                departmentName = deptName,
                accountStatus = AccountStatus.ACTIVE.name,
                preferredLanguage = "en",
                photoUrl = authUser.photoUrl?.toString()
            )
            db.collection("users").document(uid).set(account.toCreateMap()).await()

            if (matchedEmployeeDoc != null && matchedEmployee != null) {
                val empUpdates = mutableMapOf<String, Any>(
                    "updatedAt" to FieldValue.serverTimestamp(),
                    "updatedBy" to uid
                )
                if (matchedEmployee.uid.isBlank()) {
                    empUpdates["uid"] = uid
                }
                if (isBootstrappedSuperAdmin &&
                    (matchedEmployee.role != UserRole.SUPER_ADMIN.name || matchedEmployee.accountStatus != AccountStatus.ACTIVE.name)
                ) {
                    empUpdates["role"] = UserRole.SUPER_ADMIN.name
                    empUpdates["accountStatus"] = AccountStatus.ACTIVE.name
                    empUpdates["departmentId"] = deptId
                    empUpdates["departmentName"] = deptName
                }
                if (empUpdates.size > 2) {
                    matchedEmployeeDoc.reference.update(empUpdates).await()
                }
            } else if (matchedEmployee == null) {
                val newEmp = Employee(
                    employeeCode = empCode,
                    uid = uid,
                    name = displayName,
                    mobileNumber = "",
                    email = email,
                    departmentId = deptId,
                    departmentName = deptName,
                    designation = if (isBootstrappedSuperAdmin) "Plant & Operations Director" else "Staff Member",
                    category = if (isBootstrappedSuperAdmin) "Administration" else "Sales Staff",
                    reportingManagerId = "NI000",
                    reportingManagerName = "National Industries HQ",
                    dateOfJoining = com.example.domain.PerformanceCalculator.todayIso(),
                    loginId = email,
                    role = assignedRole,
                    accountStatus = AccountStatus.ACTIVE.name,
                    demoData = false
                )
                db.collection("employees").document(uid).set(newEmp.toCreateMap(uid)).await()
            }

            if (isBootstrappedSuperAdmin) {
                promoteEmployeeDocsForUser(db, uid, email, normalizedEmail)
                syncBootstrappedSuperAdmins(db, uid)
            }

            Result.success(account.copy(id = uid))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userPath)
            Result.failure(e)
        }
    }

    private suspend fun findEmployeeDocByEmail(
        db: FirebaseFirestore,
        email: String,
        normalizedEmail: String
    ): DocumentSnapshot? {
        if (normalizedEmail.isBlank()) return null
        val exactSnap = db.collection("employees")
            .whereEqualTo("email", email)
            .get()
            .await()
        exactSnap.documents.firstOrNull()?.let { return it }
        if (normalizedEmail != email) {
            val lowerSnap = db.collection("employees")
                .whereEqualTo("email", normalizedEmail)
                .get()
                .await()
            return lowerSnap.documents.firstOrNull()
        }
        return null
    }

    private suspend fun linkMatchingEmployeeIfNeeded(
        db: FirebaseFirestore,
        uid: String,
        email: String,
        normalizedEmail: String
    ) {
        if (normalizedEmail.isBlank()) return
        try {
            val doc = findEmployeeDocByEmail(db, email, normalizedEmail) ?: return
            val existingUid = doc.getString("uid") ?: ""
            if (existingUid.isBlank()) {
                doc.reference.update(
                    mapOf(
                        "uid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp(),
                        "updatedBy" to uid
                    )
                ).await()
            }
        } catch (_: Exception) {
            // Non-blocking enrichment
        }
    }

    private suspend fun promoteEmployeeDocsForUser(
        db: FirebaseFirestore,
        uid: String,
        email: String,
        normalizedEmail: String
    ) {
        try {
            val docs = linkedMapOf<String, DocumentSnapshot>()
            val byId = db.collection("employees").document(uid).get().await()
            if (byId.exists()) docs[byId.id] = byId

            db.collection("employees").whereEqualTo("uid", uid).get().await()
                .documents.forEach { docs[it.id] = it }

            if (email.isNotBlank()) {
                db.collection("employees").whereEqualTo("email", email).get().await()
                    .documents.forEach { docs[it.id] = it }
            }
            if (normalizedEmail.isNotBlank() && normalizedEmail != email) {
                db.collection("employees").whereEqualTo("email", normalizedEmail).get().await()
                    .documents.forEach { docs[it.id] = it }
            }

            docs.values.forEach { doc ->
                val curRole = doc.getString("role") ?: ""
                val curStatus = doc.getString("accountStatus") ?: ""
                val curUid = doc.getString("uid") ?: ""
                val curDeptId = doc.getString("departmentId") ?: ""
                val isDemo = doc.getBoolean("demoData") ?: false
                if (!isDemo && (curRole != UserRole.SUPER_ADMIN.name || curStatus != AccountStatus.ACTIVE.name || curUid.isBlank())) {
                    val updates = mutableMapOf<String, Any>(
                        "role" to UserRole.SUPER_ADMIN.name,
                        "accountStatus" to AccountStatus.ACTIVE.name,
                        "updatedAt" to FieldValue.serverTimestamp(),
                        "updatedBy" to uid
                    )
                    if (curUid.isBlank()) updates["uid"] = uid
                    if (curDeptId.isBlank() || curDeptId == "sales") {
                        updates["departmentId"] = "admin"
                        updates["departmentName"] = "Administration"
                    }
                    doc.reference.update(updates).await()
                }
            }
        } catch (_: Exception) {
            // Non-blocking enrichment
        }
    }

    private suspend fun syncBootstrappedSuperAdmins(db: FirebaseFirestore, actorUid: String) {
        try {
            val uidByNormalizedEmail = mutableMapOf<String, String>()
            val allUsers = db.collection("users").get().await()
            allUsers.documents.forEach { doc ->
                val email = (doc.getString("email") ?: "").trim().lowercase()
                if (email in BOOTSTRAPPED_ADMIN_EMAILS) {
                    val docUid = doc.getString("uid")?.takeIf { it.isNotBlank() } ?: doc.id
                    uidByNormalizedEmail[email] = docUid
                    val curRole = doc.getString("role") ?: ""
                    val curStatus = doc.getString("accountStatus") ?: ""
                    val curDeptId = doc.getString("departmentId") ?: ""
                    if (curRole != UserRole.SUPER_ADMIN.name || curStatus != AccountStatus.ACTIVE.name) {
                        val updates = mutableMapOf<String, Any>(
                            "role" to UserRole.SUPER_ADMIN.name,
                            "accountStatus" to AccountStatus.ACTIVE.name,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        if (curDeptId.isBlank() || curDeptId == "sales") {
                            updates["departmentId"] = "admin"
                            updates["departmentName"] = "Administration"
                        }
                        doc.reference.update(updates).await()
                    }
                }
            }

            val allEmployees = db.collection("employees").get().await()
            allEmployees.documents.forEach { doc ->
                val email = (doc.getString("email") ?: "").trim().lowercase()
                if (email in BOOTSTRAPPED_ADMIN_EMAILS) {
                    val curRole = doc.getString("role") ?: ""
                    val curStatus = doc.getString("accountStatus") ?: ""
                    val curUid = doc.getString("uid") ?: ""
                    val resolvedUid = curUid.ifBlank { uidByNormalizedEmail[email] ?: "" }
                    val curDeptId = doc.getString("departmentId") ?: ""
                    if (curRole != UserRole.SUPER_ADMIN.name || curStatus != AccountStatus.ACTIVE.name || (curUid.isBlank() && resolvedUid.isNotBlank())) {
                        val updates = mutableMapOf<String, Any>(
                            "role" to UserRole.SUPER_ADMIN.name,
                            "accountStatus" to AccountStatus.ACTIVE.name,
                            "updatedAt" to FieldValue.serverTimestamp(),
                            "updatedBy" to actorUid
                        )
                        if (curUid.isBlank() && resolvedUid.isNotBlank()) {
                            updates["uid"] = resolvedUid
                        }
                        if (curDeptId.isBlank() || curDeptId == "sales") {
                            updates["departmentId"] = "admin"
                            updates["departmentName"] = "Administration"
                        }
                        doc.reference.update(updates).await()
                    }
                }
            }
        } catch (_: Exception) {
            // Non-blocking enrichment
        }
    }
}
