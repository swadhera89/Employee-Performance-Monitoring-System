import { initializeApp, getApps, deleteApp } from "https://www.gstatic.com/firebasejs/11.6.1/firebase-app.js";
import {
  getAuth,
  GoogleAuthProvider,
  signInWithPopup,
  signOut,
  onAuthStateChanged
} from "https://www.gstatic.com/firebasejs/11.6.1/firebase-auth.js";
import {
  getFirestore,
  collection,
  doc,
  getDoc,
  getDocs,
  setDoc,
  addDoc,
  updateDoc,
  deleteDoc,
  onSnapshot,
  query,
  where,
  serverTimestamp,
  writeBatch
} from "https://www.gstatic.com/firebasejs/11.6.1/firebase-firestore.js";

const DEFAULT_PROJECT_META = {
  projectId: "gen-lang-client-0117011860",
  authDomain: "gen-lang-client-0117011860.firebaseapp.com",
  storageBucket: "gen-lang-client-0117011860.firebasestorage.app",
  messagingSenderId: "990309937550",
  databaseId: "ai-studio-android-niperfor-22c3111b-4d45-4940-bbca-4c291adc8d9c",
  apiKey: "",
  appId: ""
};

const BOOTSTRAPPED_ADMIN_EMAILS = new Set([
  "it.helpdesk@nationalindustries.in",
  "hrm-u3@nationalindustries.in"
]);

const CATEGORIES = [
  "Sales Staff",
  "Production Staff",
  "Quality Control",
  "Maintenance",
  "Warehouse",
  "Dispatch",
  "Administration",
  "Other"
];

const CONFIG_STORAGE_KEY = "ni_web_admin_firebase_config_v1";

const state = {
  app: null,
  auth: null,
  db: null,
  user: null,
  account: null,
  section: "overview",
  targetTab: "schedule", // schedule | sales | production | requests
  scope: "live", // live | demo
  search: "",
  deptFilter: "ALL",
  statusFilter: "ALL",
  departments: [],
  employees: [],
  users: [],
  salesTargets: [],
  productionTargets: [],
  tasks: [],
  changeRequests: [],
  auditLogs: [],
  unsubs: []
};

// --- DOM Refs ---
const authView = document.getElementById("authView");
const appShell = document.getElementById("appShell");
const authError = document.getElementById("authError");
const configBanner = document.getElementById("configBanner");
const googleSignInBtn = document.getElementById("googleSignInBtn");
const openFirebaseConfigBtn = document.getElementById("openFirebaseConfigBtn");
const editConfigFromShellBtn = document.getElementById("editConfigFromShellBtn");
const signOutBtn = document.getElementById("signOutBtn");
const mainContent = document.getElementById("mainContent");
const pageTitle = document.getElementById("pageTitle");
const pageSubtitle = document.getElementById("pageSubtitle");
const globalSearchInput = document.getElementById("globalSearchInput");
const pendingApprovalsBadge = document.getElementById("pendingApprovalsBadge");
const currentUserName = document.getElementById("currentUserName");
const currentUserEmail = document.getElementById("currentUserEmail");
const currentUserRole = document.getElementById("currentUserRole");

const modalBackdrop = document.getElementById("modalBackdrop");
const modalTitle = document.getElementById("modalTitle");
const modalForm = document.getElementById("modalForm");
const modalBody = document.getElementById("modalBody");
const modalCloseBtn = document.getElementById("modalCloseBtn");
const modalCancelBtn = document.getElementById("modalCancelBtn");
const toastEl = document.getElementById("toast");

let modalSubmitHandler = null;

// --- Utilities ---
function escapeHtml(value) {
  return String(value ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

function showToast(message) {
  toastEl.textContent = message;
  toastEl.classList.remove("hidden");
  clearTimeout(showToast._timer);
  showToast._timer = setTimeout(() => toastEl.classList.add("hidden"), 3200);
}

function showAuthError(msg) {
  if (!msg) {
    authError.classList.add("hidden");
    authError.textContent = "";
    return;
  }
  authError.textContent = msg;
  authError.classList.remove("hidden");
}

function toIsoDate(ms) {
  if (!ms || ms <= 0) return new Date().toISOString().slice(0, 10);
  const d = new Date(Number(ms));
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, "0");
  const day = String(d.getDate()).padStart(2, "0");
  return `${y}-${m}-${day}`;
}

function formatDisplayDate(ms) {
  if (!ms || ms <= 0) return "-";
  const d = new Date(Number(ms));
  const day = String(d.getDate()).padStart(2, "0");
  const m = String(d.getMonth() + 1).padStart(2, "0");
  const y = d.getFullYear();
  return `${day}-${m}-${y}`;
}

function parseIsoToMillis(iso, endOfDay = false) {
  if (!iso || !/^\d{4}-\d{2}-\d{2}$/.test(iso)) return null;
  const [y, m, d] = iso.split("-").map(Number);
  const dt = endOfDay
    ? new Date(y, m - 1, d, 23, 59, 59, 0)
    : new Date(y, m - 1, d, 0, 0, 0, 0);
  return Math.trunc(dt.getTime());
}

function formatCurrency(val) {
  return new Intl.NumberFormat("en-IN", {
    style: "currency",
    currency: "INR",
    maximumFractionDigits: 0
  }).format(Number(val || 0));
}

function loadConfig() {
  try {
    const raw = localStorage.getItem(CONFIG_STORAGE_KEY);
    if (!raw) return { ...DEFAULT_PROJECT_META };
    return { ...DEFAULT_PROJECT_META, ...JSON.parse(raw) };
  } catch {
    return { ...DEFAULT_PROJECT_META };
  }
}

function hasValidWebConfig(cfg) {
  return Boolean(cfg.apiKey && cfg.projectId && cfg.appId && cfg.databaseId);
}

function isSuperAdmin() {
  return state.account?.role === "SUPER_ADMIN";
}

function isDemoScope() {
  return state.scope === "demo";
}

function scoped(list) {
  const demo = isDemoScope();
  return list.filter((item) => Boolean(item.demoData) === demo);
}

// --- Modal Helpers ---
function openModal(title, fieldsHtml, onSubmit, options = {}) {
  const modalEl = modalBackdrop.querySelector(".modal");
  const saveBtn = document.getElementById("modalSaveBtn");
  modalEl.classList.toggle("modal-wide", Boolean(options.wide));
  saveBtn.textContent = options.saveLabel || "Save Changes";
  saveBtn.disabled = Boolean(options.saveDisabled);
  modalTitle.textContent = title;
  modalBody.innerHTML = fieldsHtml;
  modalSubmitHandler = onSubmit;
  modalBackdrop.classList.remove("hidden");
}

function closeModal() {
  const modalEl = modalBackdrop.querySelector(".modal");
  const saveBtn = document.getElementById("modalSaveBtn");
  modalEl.classList.remove("modal-wide");
  saveBtn.textContent = "Save Changes";
  saveBtn.disabled = false;
  modalBackdrop.classList.add("hidden");
  modalBody.innerHTML = "";
  modalSubmitHandler = null;
}

modalCloseBtn.addEventListener("click", closeModal);
modalCancelBtn.addEventListener("click", closeModal);
modalBackdrop.addEventListener("click", (e) => {
  if (e.target === modalBackdrop) closeModal();
});
modalForm.addEventListener("submit", async (e) => {
  e.preventDefault();
  if (!modalSubmitHandler) return;
  const saveBtn = document.getElementById("modalSaveBtn");
  saveBtn.disabled = true;
  try {
    await modalSubmitHandler(new FormData(modalForm));
    closeModal();
  } catch (err) {
    alert(err?.message || "Failed to save record");
  } finally {
    saveBtn.disabled = false;
  }
});

// --- Firebase Connection ---
function openFirebaseConfigModal() {
  const cfg = loadConfig();
  openModal(
    "Firebase Web App Configuration",
    `
      <div class="field field-full">
        <label>Web API Key (from Firebase Console &rarr; Project Settings &rarr; Web App)</label>
        <input name="apiKey" type="password" required value="${escapeHtml(cfg.apiKey)}" placeholder="AIza..." />
      </div>
      <div class="field field-full">
        <label>Firebase Web App ID</label>
        <input name="appId" type="text" required value="${escapeHtml(cfg.appId)}" placeholder="1:990309937550:web:..." />
      </div>
      <div class="field">
        <label>Project ID</label>
        <input name="projectId" type="text" required value="${escapeHtml(cfg.projectId)}" />
      </div>
      <div class="field">
        <label>Auth Domain</label>
        <input name="authDomain" type="text" required value="${escapeHtml(cfg.authDomain)}" />
      </div>
      <div class="field field-full">
        <label>Firestore Database ID</label>
        <input name="databaseId" type="text" required value="${escapeHtml(cfg.databaseId)}" />
      </div>
    `,
    async (fd) => {
      const nextCfg = {
        ...DEFAULT_PROJECT_META,
        apiKey: fd.get("apiKey").trim(),
        appId: fd.get("appId").trim(),
        projectId: fd.get("projectId").trim(),
        authDomain: fd.get("authDomain").trim(),
        databaseId: fd.get("databaseId").trim()
      };
      localStorage.setItem(CONFIG_STORAGE_KEY, JSON.stringify(nextCfg));
      await initFirebase();
      showToast("Firebase Web configuration saved");
    }
  );
}

async function clearListeners() {
  state.unsubs.forEach((u) => {
    try { u(); } catch {}
  });
  state.unsubs = [];
}

async function initFirebase() {
  await clearListeners();
  const cfg = loadConfig();
  if (!hasValidWebConfig(cfg)) {
    configBanner.classList.remove("hidden");
    googleSignInBtn.disabled = true;
    return;
  }
  configBanner.classList.add("hidden");
  googleSignInBtn.disabled = false;

  for (const existingApp of getApps()) {
    await deleteApp(existingApp);
  }
  state.app = initializeApp({
    apiKey: cfg.apiKey,
    authDomain: cfg.authDomain,
    projectId: cfg.projectId,
    storageBucket: cfg.storageBucket,
    messagingSenderId: cfg.messagingSenderId,
    appId: cfg.appId
  });
  state.auth = getAuth(state.app);
  state.db = getFirestore(state.app, cfg.databaseId);

  onAuthStateChanged(state.auth, async (user) => {
    state.user = user;
    if (!user) {
      await clearListeners();
      state.account = null;
      authView.classList.remove("hidden");
      appShell.classList.add("hidden");
      return;
    }
    try {
      await bootstrapSignedInAdmin(user);
    } catch (err) {
      showAuthError(err?.message || "Unable to verify admin access.");
      await signOut(state.auth);
    }
  });
}

async function bootstrapSignedInAdmin(user) {
  showAuthError("");
  const email = (user.email || "").trim();
  const normalizedEmail = email.toLowerCase();
  const isBootstrapped = user.emailVerified && BOOTSTRAPPED_ADMIN_EMAILS.has(normalizedEmail);

  const userRef = doc(state.db, "users", user.uid);
  const snap = await getDoc(userRef);
  let account;

  if (snap.exists()) {
    account = { id: snap.id, ...snap.data() };
    if (isBootstrapped && (account.role !== "SUPER_ADMIN" || account.accountStatus !== "ACTIVE")) {
      await updateDoc(userRef, {
        role: "SUPER_ADMIN",
        accountStatus: "ACTIVE",
        departmentId: account.departmentId && account.departmentId !== "sales" ? account.departmentId : "admin",
        departmentName: account.departmentId && account.departmentId !== "sales" ? account.departmentName : "Administration",
        updatedAt: serverTimestamp()
      });
      account.role = "SUPER_ADMIN";
      account.accountStatus = "ACTIVE";
    }
  } else if (isBootstrapped) {
    account = {
      uid: user.uid,
      email,
      displayName: user.displayName || email.split("@")[0] || "NI Super Admin",
      role: "SUPER_ADMIN",
      employeeId: "NI000",
      departmentId: "admin",
      departmentName: "Administration",
      accountStatus: "ACTIVE",
      preferredLanguage: "en"
    };
    await setDoc(userRef, {
      ...account,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    });
  } else {
    throw new Error("No admin profile found for this Google account.");
  }

  if (account.role !== "SUPER_ADMIN" && account.role !== "DEPARTMENT_ADMIN") {
    throw new Error(`Access denied: account role is ${account.role}. Only Super Admin or Department Supervisor accounts may use the Web Admin Panel.`);
  }
  if (account.accountStatus !== "ACTIVE") {
    throw new Error("This admin account is INACTIVE.");
  }

  state.account = account;
  if (account.role === "SUPER_ADMIN") {
    await promoteBootstrappedAccountsIfNeeded(user.uid);
  }

  currentUserName.textContent = account.displayName || "Admin";
  currentUserEmail.textContent = account.email || "";
  currentUserRole.textContent = account.role;
  authView.classList.add("hidden");
  appShell.classList.remove("hidden");

  startRealtimeListeners();
}

async function promoteBootstrappedAccountsIfNeeded(actorUid) {
  try {
    const usersSnap = await getDocs(collection(state.db, "users"));
    const uidByEmail = new Map();
    for (const d of usersSnap.docs) {
      const data = d.data();
      const em = String(data.email || "").trim().toLowerCase();
      if (BOOTSTRAPPED_ADMIN_EMAILS.has(em)) {
        uidByEmail.set(em, data.uid || d.id);
        if (data.role !== "SUPER_ADMIN" || data.accountStatus !== "ACTIVE") {
          await updateDoc(d.ref, {
            role: "SUPER_ADMIN",
            accountStatus: "ACTIVE",
            departmentId: data.departmentId && data.departmentId !== "sales" ? data.departmentId : "admin",
            departmentName: data.departmentId && data.departmentId !== "sales" ? data.departmentName : "Administration",
            updatedAt: serverTimestamp()
          });
        }
      }
    }
    const empsSnap = await getDocs(collection(state.db, "employees"));
    for (const d of empsSnap.docs) {
      const data = d.data();
      const em = String(data.email || "").trim().toLowerCase();
      if (BOOTSTRAPPED_ADMIN_EMAILS.has(em)) {
        const linkedUid = data.uid || uidByEmail.get(em) || "";
        if (data.role !== "SUPER_ADMIN" || data.accountStatus !== "ACTIVE" || (!data.uid && linkedUid)) {
          const patch = {
            role: "SUPER_ADMIN",
            accountStatus: "ACTIVE",
            updatedAt: serverTimestamp(),
            updatedBy: actorUid
          };
          if (!data.uid && linkedUid) patch.uid = linkedUid;
          if (!data.departmentId || data.departmentId === "sales") {
            patch.departmentId = "admin";
            patch.departmentName = "Administration";
          }
          await updateDoc(d.ref, patch);
        }
      }
    }
  } catch {
    // Non-blocking enrichment
  }
}

function startRealtimeListeners() {
  clearListeners();
  const role = state.account.role;
  const deptId = state.account.departmentId;

  const listenCol = (colName, scopedByDept, targetKey) => {
    const baseRef = collection(state.db, colName);
    const q = role === "DEPARTMENT_ADMIN" && scopedByDept
      ? query(baseRef, where("departmentId", "==", deptId))
      : baseRef;
    const unsub = onSnapshot(q, (snap) => {
      state[targetKey] = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
      render();
    }, (err) => {
      console.warn(`Listener error on ${colName}:`, err);
    });
    state.unsubs.push(unsub);
  };

  listenCol("departments", false, "departments");
  listenCol("employees", true, "employees");
  listenCol("sales_targets", true, "salesTargets");
  listenCol("production_targets", true, "productionTargets");
  listenCol("tasks", true, "tasks");
  listenCol("target_change_requests", true, "changeRequests");
  listenCol("audit_logs", true, "auditLogs");

  if (role === "SUPER_ADMIN") {
    listenCol("users", false, "users");
  }
}

// --- CRUD Operations ---
async function saveDepartment(existing, fd) {
  const uid = state.user.uid;
  const code = fd.get("code").trim().toUpperCase();
  const name = fd.get("name").trim();
  const headName = fd.get("headName").trim() || "Department Head";
  const headEmployeeId = fd.get("headEmployeeId").trim();
  const active = fd.get("active") === "true";

  if (existing) {
    await updateDoc(doc(state.db, "departments", existing.id), {
      code,
      name,
      headEmployeeId,
      headName,
      active,
      updatedAt: serverTimestamp(),
      updatedBy: uid
    });
    showToast("Department updated");
  } else {
    const docId = code.toLowerCase().replace(/[^a-z0-9_-]/g, "_");
    await setDoc(doc(state.db, "departments", docId), {
      code,
      name,
      headEmployeeId,
      headName,
      active,
      demoData: isDemoScope(),
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
      createdBy: uid,
      updatedBy: uid
    });
    showToast("Department created");
  }
}

async function removeDepartment(id) {
  if (!confirm("Delete this department?")) return;
  await deleteDoc(doc(state.db, "departments", id));
  showToast("Department deleted");
}

async function saveEmployee(existing, fd) {
  const actorUid = state.user.uid;
  const employeeCode = fd.get("employeeCode").trim();
  const name = fd.get("name").trim();
  const email = fd.get("email").trim();
  const mobileNumber = fd.get("mobileNumber").trim();
  const departmentId = fd.get("departmentId");
  const deptObj = state.departments.find((d) => d.id === departmentId);
  const departmentName = deptObj?.name || fd.get("departmentName") || departmentId;
  const designation = fd.get("designation").trim() || "Staff";
  const category = fd.get("category");
  const reportingManagerName = fd.get("reportingManagerName").trim() || "HQ";
  const dateOfJoining = fd.get("dateOfJoining").trim() || toIsoDate(Date.now());
  const role = fd.get("role");
  const accountStatus = fd.get("accountStatus");

  let linkedUid = existing?.uid || "";
  if (!linkedUid && state.users.length > 0) {
    const matchUser = state.users.find((u) => String(u.email || "").trim().toLowerCase() === email.toLowerCase());
    if (matchUser) linkedUid = matchUser.uid || matchUser.id;
  }

  const batch = writeBatch(state.db);
  if (existing) {
    const patch = {
      name,
      mobileNumber,
      email,
      departmentId,
      departmentName,
      designation,
      category,
      reportingManagerId: existing.reportingManagerId || "",
      reportingManagerName,
      dateOfJoining,
      loginId: email,
      role,
      accountStatus,
      updatedAt: serverTimestamp(),
      updatedBy: actorUid
    };
    if (linkedUid && !existing.uid) patch.uid = linkedUid;
    batch.update(doc(state.db, "employees", existing.id), patch);
  } else {
    const newRef = doc(collection(state.db, "employees"));
    batch.set(newRef, {
      employeeCode,
      uid: linkedUid,
      name,
      mobileNumber,
      email,
      departmentId,
      departmentName,
      designation,
      category,
      reportingManagerId: "",
      reportingManagerName,
      dateOfJoining,
      loginId: email,
      role,
      accountStatus,
      demoData: isDemoScope(),
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
      createdBy: actorUid,
      updatedBy: actorUid
    });
  }

  if (linkedUid) {
    const userRef = doc(state.db, "users", linkedUid);
    const userSnap = await getDoc(userRef);
    if (userSnap.exists()) {
      batch.update(userRef, {
        role,
        employeeId: employeeCode,
        departmentId,
        departmentName,
        accountStatus,
        updatedAt: serverTimestamp()
      });
    }
  }

  await batch.commit();
  showToast(existing ? "Employee master updated" : "Employee created");
}

async function removeEmployee(id) {
  if (!confirm("Delete this employee record?")) return;
  await deleteDoc(doc(state.db, "employees", id));
  showToast("Employee removed");
}

// --- Bulk CSV Import (Employees Master) ---
const FALLBACK_DEPARTMENTS = [
  { id: "sales", code: "SLS", name: "Sales" },
  { id: "production", code: "PRD", name: "Production" },
  { id: "quality", code: "QAC", name: "Quality Control" },
  { id: "maintenance", code: "MNT", name: "Maintenance" },
  { id: "warehouse", code: "WHS", name: "Warehouse" },
  { id: "dispatch", code: "DSP", name: "Dispatch" },
  { id: "admin", code: "ADM", name: "Administration" }
];

function parseCsvText(rawText) {
  const text = String(rawText || "").replace(/^\uFEFF/, "");
  const rows = [];
  let row = [];
  let cell = "";
  let inQuotes = false;

  for (let i = 0; i < text.length; i++) {
    const ch = text[i];
    if (ch === '"') {
      if (inQuotes && text[i + 1] === '"') {
        cell += '"';
        i++;
      } else {
        inQuotes = !inQuotes;
      }
    } else if (ch === "," && !inQuotes) {
      row.push(cell.trim());
      cell = "";
    } else if ((ch === "\r" || ch === "\n") && !inQuotes) {
      if (ch === "\r" && text[i + 1] === "\n") i++;
      row.push(cell.trim());
      if (row.some((c) => c.length > 0)) rows.push(row);
      row = [];
      cell = "";
    } else {
      cell += ch;
    }
  }
  row.push(cell.trim());
  if (row.some((c) => c.length > 0)) rows.push(row);
  return rows;
}

function mapEmployeeCsvHeaders(headers) {
  const mapping = {};
  headers.forEach((raw, idx) => {
    const h = String(raw || "").trim().toLowerCase().replace(/[\s_]+/g, " ");
    if ((h === "employee code" || h === "employee id" || h === "emp id" || h === "emp code" || h === "code" || h === "id") && mapping.employeeCode === undefined) {
      mapping.employeeCode = idx;
    } else if ((h === "name" || h === "full name" || h === "employee name" || h === "staff name") && mapping.name === undefined) {
      mapping.name = idx;
    } else if ((h === "email" || h === "email address" || h === "google email" || h === "login id") && mapping.email === undefined) {
      mapping.email = idx;
    } else if ((h === "mobile" || h === "mobile number" || h === "phone" || h === "phone number" || h === "contact") && mapping.mobileNumber === undefined) {
      mapping.mobileNumber = idx;
    } else if ((h === "department" || h === "department name" || h === "dept" || h === "department id") && mapping.department === undefined) {
      mapping.department = idx;
    } else if ((h === "designation" || h === "title" || h === "job title") && mapping.designation === undefined) {
      mapping.designation = idx;
    } else if ((h === "category" || h === "staff category") && mapping.category === undefined) {
      mapping.category = idx;
    } else if ((h === "reporting manager" || h === "reporting manager name" || h === "manager" || h === "supervisor") && mapping.reportingManagerName === undefined) {
      mapping.reportingManagerName = idx;
    } else if ((h === "date of joining" || h === "joining date" || h === "doj") && mapping.dateOfJoining === undefined) {
      mapping.dateOfJoining = idx;
    } else if ((h === "role" || h === "access role") && mapping.role === undefined) {
      mapping.role = idx;
    } else if ((h === "status" || h === "account status") && mapping.accountStatus === undefined) {
      mapping.accountStatus = idx;
    }
  });
  return mapping;
}

function resolveDepartmentFromCsv(rawDept) {
  const trimmed = String(rawDept || "").trim();
  const avail = scoped(state.departments);
  const pool = avail.length ? avail : FALLBACK_DEPARTMENTS;
  const lower = trimmed.toLowerCase();
  if (!trimmed) {
    return { departmentId: "admin", departmentName: "Administration" };
  }
  const match = pool.find(
    (d) =>
      String(d.id || "").toLowerCase() === lower ||
      String(d.code || "").toLowerCase() === lower ||
      String(d.name || "").toLowerCase() === lower
  );
  if (match) {
    return { departmentId: match.id, departmentName: match.name };
  }
  const slug = lower.replace(/[^a-z0-9_-]/g, "_").replace(/^_+|_+$/g, "").slice(0, 64) || "general";
  return { departmentId: slug, departmentName: trimmed.slice(0, 120) };
}

function normalizeRoleFromCsv(rawRole) {
  const r = String(rawRole || "").trim().toUpperCase().replace(/[\s/-]+/g, "_");
  if (r === "SUPER_ADMIN" || r === "SUPERADMIN" || r === "ADMIN") return "SUPER_ADMIN";
  if (r === "DEPARTMENT_ADMIN" || r === "DEPT_ADMIN" || r === "SUPERVISOR" || r === "DEPARTMENT_SUPERVISOR") return "DEPARTMENT_ADMIN";
  if (!r || r === "EMPLOYEE" || r === "STAFF" || r === "EMPLOYEE_STAFF") return "EMPLOYEE";
  return null;
}

function normalizeStatusFromCsv(rawStatus) {
  const s = String(rawStatus || "").trim().toUpperCase();
  if (!s || s === "ACTIVE") return "ACTIVE";
  if (s === "INACTIVE" || s === "DISABLED") return "INACTIVE";
  return null;
}

function normalizeDojFromCsv(rawDate) {
  const trimmed = String(rawDate || "").trim();
  if (!trimmed) return toIsoDate(Date.now());
  if (/^\d{4}-\d{2}-\d{2}$/.test(trimmed)) return trimmed;
  const dmy = trimmed.match(/^(\d{2})[-/](\d{2})[-/](\d{4})$/);
  if (dmy) return `${dmy[3]}-${dmy[2]}-${dmy[1]}`;
  return trimmed.slice(0, 40);
}

function validateEmployeeCsvRows(csvText, overwriteDuplicates) {
  const matrix = parseCsvText(csvText);
  if (matrix.length < 2) {
    return { headers: matrix[0] || [], rows: [], error: "CSV must include a header row and at least one employee row." };
  }
  const headers = matrix[0];
  const mapping = mapEmployeeCsvHeaders(headers);
  if (mapping.employeeCode === undefined || mapping.name === undefined || mapping.email === undefined) {
    return {
      headers,
      rows: [],
      error: "CSV headers must include Employee Code, Name, and Email columns (click Download CSV Template for format)."
    };
  }

  const existingEmps = scoped(state.employees);
  const seenCodes = new Set();
  const seenEmails = new Set();
  const usersByEmail = new Map();
  state.users.forEach((u) => {
    const em = String(u.email || "").trim().toLowerCase();
    if (em) usersByEmail.set(em, u.uid || u.id);
  });

  const rows = matrix.slice(1).map((cols, idx) => {
    const cell = (k) => (mapping[k] !== undefined ? String(cols[mapping[k]] || "").trim() : "");
    const rowNumber = idx + 2;
    const errors = [];

    const employeeCode = cell("employeeCode");
    const name = cell("name");
    const email = cell("email");
    const mobileNumber = cell("mobileNumber").slice(0, 30);
    const dept = resolveDepartmentFromCsv(cell("department"));
    const designation = (cell("designation") || "Staff Member").slice(0, 120);
    const rawCat = cell("category");
    const category = (CATEGORIES.find((c) => c.toLowerCase() === rawCat.toLowerCase()) || rawCat || "Other").slice(0, 80);
    const reportingManagerName = (cell("reportingManagerName") || "HQ").slice(0, 120);
    const dateOfJoining = normalizeDojFromCsv(cell("dateOfJoining"));
    const role = normalizeRoleFromCsv(cell("role"));
    const accountStatus = normalizeStatusFromCsv(cell("accountStatus"));

    if (employeeCode.length < 2 || employeeCode.length > 40) {
      errors.push("Employee Code must be 2–40 chars");
    }
    if (name.length < 2 || name.length > 120) {
      errors.push("Name must be 2–120 chars");
    }
    if (!email.includes("@") || email.length < 3 || email.length > 200) {
      errors.push("Valid Email required");
    }
    if (!role) {
      errors.push(`Invalid Role '${cell("role")}'`);
    }
    if (!accountStatus) {
      errors.push(`Invalid Status '${cell("accountStatus")}'`);
    }

    const codeKey = employeeCode.toLowerCase();
    const emailKey = email.toLowerCase();
    if (codeKey && seenCodes.has(codeKey)) {
      errors.push(`Duplicate Employee Code '${employeeCode}' inside CSV`);
    }
    if (emailKey && seenEmails.has(emailKey)) {
      errors.push(`Duplicate Email '${email}' inside CSV`);
    }
    if (codeKey) seenCodes.add(codeKey);
    if (emailKey) seenEmails.add(emailKey);

    const existingMatch = existingEmps.find(
      (e) =>
        (codeKey && String(e.employeeCode || "").trim().toLowerCase() === codeKey) ||
        (emailKey && String(e.email || "").trim().toLowerCase() === emailKey)
    );

    const linkedUid = existingMatch?.uid || usersByEmail.get(emailKey) || "";
    let action = "CREATE";
    if (errors.length > 0) {
      action = "ERROR";
    } else if (existingMatch) {
      action = overwriteDuplicates ? "UPDATE" : "SKIP";
    }

    return {
      rowNumber,
      action,
      errors,
      existingMatch,
      data: {
        employeeCode,
        uid: linkedUid,
        name,
        mobileNumber,
        email,
        departmentId: dept.departmentId,
        departmentName: dept.departmentName,
        designation,
        category,
        reportingManagerId: existingMatch?.reportingManagerId || "",
        reportingManagerName,
        dateOfJoining,
        loginId: email,
        role: role || "EMPLOYEE",
        accountStatus: accountStatus || "ACTIVE",
        demoData: isDemoScope()
      }
    };
  });

  return { headers, rows, error: null };
}

function downloadEmployeeCsvTemplate() {
  const csv = [
    "Employee Code,Name,Email,Mobile Number,Department,Designation,Category,Reporting Manager,Date of Joining,Role,Account Status",
    "NI201,Aarav Sharma,aarav.sharma@nationalindustries.in,+91 9876543210,Sales,Senior Sales Executive,Sales Staff,Vikram Mehta,2026-01-15,EMPLOYEE,ACTIVE",
    "NI202,Priya Nair,priya.nair@nationalindustries.in,+91 9811122233,Production,Production Supervisor,Production Staff,Vikram Mehta,2025-11-01,DEPARTMENT_ADMIN,ACTIVE"
  ].join("\n");
  const blob = new Blob([csv], { type: "text/csv;charset=utf-8;" });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = "ni_employees_master_template.csv";
  document.body.appendChild(a);
  a.click();
  a.remove();
  URL.revokeObjectURL(url);
  showToast("CSV template downloaded");
}

async function commitEmployeeCsvImport(fileName, validationResult, overwriteDuplicates) {
  const actorUid = state.user.uid;
  const actionable = validationResult.rows.filter((r) => r.action === "CREATE" || r.action === "UPDATE");
  if (actionable.length === 0) {
    throw new Error("No valid new or updatable employee rows to import.");
  }

  let importedCount = 0;
  let updatedCount = 0;
  const skippedCount = validationResult.rows.filter((r) => r.action === "SKIP").length;
  const errorRows = validationResult.rows.filter((r) => r.action === "ERROR");

  // Chunk into batches of 180 employees (up to ~360 Firestore ops per batch, well under 500 limit)
  const chunkSize = 180;
  for (let i = 0; i < actionable.length; i += chunkSize) {
    const chunk = actionable.slice(i, i + chunkSize);
    const batch = writeBatch(state.db);
    for (const item of chunk) {
      const emp = item.data;
      if (item.action === "UPDATE" && item.existingMatch) {
        const ref = doc(state.db, "employees", item.existingMatch.id);
        const patch = {
          name: emp.name,
          mobileNumber: emp.mobileNumber,
          email: emp.email,
          departmentId: emp.departmentId,
          departmentName: emp.departmentName,
          designation: emp.designation,
          category: emp.category,
          reportingManagerId: emp.reportingManagerId,
          reportingManagerName: emp.reportingManagerName,
          dateOfJoining: emp.dateOfJoining,
          loginId: emp.email,
          role: emp.role,
          accountStatus: emp.accountStatus,
          updatedAt: serverTimestamp(),
          updatedBy: actorUid
        };
        if (emp.uid && !item.existingMatch.uid) patch.uid = emp.uid;
        batch.update(ref, patch);
        updatedCount++;
      } else {
        const ref = doc(collection(state.db, "employees"));
        batch.set(ref, {
          ...emp,
          createdAt: serverTimestamp(),
          updatedAt: serverTimestamp(),
          createdBy: actorUid,
          updatedBy: actorUid
        });
        importedCount++;
      }

      if (emp.uid) {
        const userRef = doc(state.db, "users", emp.uid);
        const userSnap = await getDoc(userRef);
        if (userSnap.exists()) {
          batch.update(userRef, {
            role: emp.role,
            employeeId: emp.employeeCode,
            departmentId: emp.departmentId,
            departmentName: emp.departmentName,
            accountStatus: emp.accountStatus,
            updatedAt: serverTimestamp()
          });
        }
      }
    }
    await batch.commit();
  }

  // Record import history & audit log
  const metaBatch = writeBatch(state.db);
  const histRef = doc(collection(state.db, "excel_import_history"));
  metaBatch.set(histRef, {
    fileName: String(fileName || "employees.csv").slice(0, 200),
    targetType: "EMPLOYEES_CSV",
    totalRows: validationResult.rows.length,
    importedCount,
    updatedCount,
    duplicateCount: skippedCount,
    failedCount: errorRows.length,
    errorSummary: errorRows.slice(0, 25).map((r) => `Row ${r.rowNumber}: ${r.errors.join("; ")}`).join("\n").slice(0, 2000),
    departmentId: "",
    demoData: isDemoScope(),
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
    createdBy: actorUid,
    updatedBy: actorUid
  });

  const auditRef = doc(collection(state.db, "audit_logs"));
  metaBatch.set(auditRef, {
    entityType: "EMPLOYEE",
    entityId: histRef.id,
    action: "BULK_CSV_IMPORT",
    fieldChanged: "employeesMaster",
    originalValue: String(fileName || "employees.csv").slice(0, 200),
    updatedValue: `Imported ${importedCount}, Updated ${updatedCount}, Skipped ${skippedCount}, Errors ${errorRows.length}`,
    actorUid,
    actorName: state.account.displayName || "Admin",
    employeeId: state.account.employeeId || "",
    departmentId: "",
    demoData: isDemoScope(),
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
    createdBy: actorUid,
    updatedBy: actorUid
  });
  await metaBatch.commit();

  showToast(`CSV import complete: ${importedCount} created, ${updatedCount} updated`);
}

function openEmployeeCsvImportModal() {
  let currentFileName = "";
  let currentCsvText = "";
  let currentResult = null;

  openModal(
    "Bulk Import Employees (CSV)",
    `
      <div class="field field-full">
        <div class="csv-upload-box">
          <div class="csv-upload-row">
            <div>
              <strong>Upload Employee Master CSV</strong>
              <div style="font-size:0.82rem;color:var(--ni-muted);">
                Required columns: <code>Employee Code</code>, <code>Name</code>, <code>Email</code>. Optional: Mobile Number, Department, Designation, Category, Reporting Manager, Date of Joining, Role, Account Status.
              </div>
            </div>
            <button type="button" id="csvTemplateInsideBtn" class="btn btn-outline btn-sm">Download Template</button>
          </div>
          <div class="csv-upload-row">
            <input id="csvFileInput" type="file" accept=".csv,text/csv" />
            <label style="display:flex;align-items:center;gap:6px;font-size:0.84rem;color:var(--ni-text);cursor:pointer;">
              <input id="csvOverwriteCheck" type="checkbox" checked />
              Update existing employees matched by Code or Email
            </label>
          </div>
        </div>
      </div>
      <div id="csvParseError" class="alert alert-error field-full hidden"></div>
      <div id="csvSummaryContainer" class="field field-full hidden"></div>
      <div id="csvPreviewContainer" class="field field-full hidden"></div>
    `,
    async () => {
      if (!currentResult || currentResult.error) {
        throw new Error("Please select a valid CSV file first.");
      }
      const overwrite = document.getElementById("csvOverwriteCheck")?.checked ?? true;
      await commitEmployeeCsvImport(currentFileName, currentResult, overwrite);
    },
    { wide: true, saveLabel: "Import to Firestore", saveDisabled: true }
  );

  const fileInput = document.getElementById("csvFileInput");
  const overwriteCheck = document.getElementById("csvOverwriteCheck");
  const templateBtn = document.getElementById("csvTemplateInsideBtn");
  const parseErrorEl = document.getElementById("csvParseError");
  const summaryEl = document.getElementById("csvSummaryContainer");
  const previewEl = document.getElementById("csvPreviewContainer");
  const saveBtn = document.getElementById("modalSaveBtn");

  function refreshPreview() {
    if (!currentCsvText) return;
    const overwrite = overwriteCheck?.checked ?? true;
    currentResult = validateEmployeeCsvRows(currentCsvText, overwrite);

    if (currentResult.error) {
      parseErrorEl.textContent = currentResult.error;
      parseErrorEl.classList.remove("hidden");
      summaryEl.classList.add("hidden");
      previewEl.classList.add("hidden");
      saveBtn.disabled = true;
      return;
    }

    parseErrorEl.classList.add("hidden");
    const rows = currentResult.rows;
    const newCount = rows.filter((r) => r.action === "CREATE").length;
    const updCount = rows.filter((r) => r.action === "UPDATE").length;
    const skipCount = rows.filter((r) => r.action === "SKIP").length;
    const errCount = rows.filter((r) => r.action === "ERROR").length;
    const actionableCount = newCount + updCount;

    summaryEl.classList.remove("hidden");
    summaryEl.innerHTML = `
      <div class="csv-summary-bar">
        <span class="pill pill-gray">Total: ${rows.length}</span>
        <span class="pill pill-green">New: ${newCount}</span>
        <span class="pill pill-teal">Updates: ${updCount}</span>
        <span class="pill pill-warn">Skipped: ${skipCount}</span>
        <span class="pill pill-red">Errors: ${errCount}</span>
      </div>
    `;

    previewEl.classList.remove("hidden");
    previewEl.innerHTML = `
      <div class="csv-preview-wrap">
        <table>
          <thead>
            <tr>
              <th>Row</th>
              <th>Action</th>
              <th>Emp Code</th>
              <th>Name</th>
              <th>Email</th>
              <th>Department</th>
              <th>Role &amp; Status</th>
              <th>Validation</th>
            </tr>
          </thead>
          <tbody>
            ${rows.map((r) => {
              const pillCls = r.action === "CREATE"
                ? "pill-green"
                : r.action === "UPDATE"
                  ? "pill-teal"
                  : r.action === "SKIP"
                    ? "pill-warn"
                    : "pill-red";
              return `
                <tr>
                  <td>${r.rowNumber}</td>
                  <td><span class="pill ${pillCls}">${escapeHtml(r.action)}</span></td>
                  <td><strong>${escapeHtml(r.data.employeeCode || "-")}</strong></td>
                  <td>${escapeHtml(r.data.name || "-")}</td>
                  <td>${escapeHtml(r.data.email || "-")}</td>
                  <td>${escapeHtml(r.data.departmentName)}</td>
                  <td>${escapeHtml(r.data.role)} • ${escapeHtml(r.data.accountStatus)}</td>
                  <td style="color:${r.errors.length ? "var(--ni-danger)" : "var(--ni-muted)"};">
                    ${r.errors.length ? escapeHtml(r.errors.join("; ")) : r.existingMatch ? "Matched existing record" : "Ready"}
                  </td>
                </tr>
              `;
            }).join("")}
          </tbody>
        </table>
      </div>
    `;

    saveBtn.disabled = actionableCount === 0;
    saveBtn.textContent = actionableCount > 0 ? `Import ${actionableCount} Employee(s)` : "Import to Firestore";
  }

  templateBtn?.addEventListener("click", downloadEmployeeCsvTemplate);
  overwriteCheck?.addEventListener("change", refreshPreview);
  fileInput?.addEventListener("change", async (ev) => {
    const file = ev.target.files?.[0];
    if (!file) return;
    currentFileName = file.name;
    currentCsvText = await file.text();
    refreshPreview();
  });
}

async function saveTask(existing, fd) {
  const actorUid = state.user.uid;
  const empId = fd.get("employeeDocId");
  const emp = scoped(state.employees).find((e) => e.id === empId || e.employeeCode === empId);
  const startDate = parseIsoToMillis(fd.get("startDate"), false);
  const deadline = parseIsoToMillis(fd.get("deadline"), true);
  if (!startDate || !deadline || deadline < startDate) {
    throw new Error("Deadline must be on or after Start Date.");
  }

  const title = fd.get("title").trim();
  const description = fd.get("description").trim();
  const priority = fd.get("priority");
  const estimatedHours = Number(fd.get("estimatedHours") || 8);
  const status = fd.get("status") || existing?.status || "NOT_STARTED";
  const progressPercentage = Math.trunc(Number(fd.get("progressPercentage") ?? existing?.progressPercentage ?? 0));
  const supervisorRemarks = fd.get("supervisorRemarks").trim();

  if (existing) {
    const patch = {
      title,
      description,
      assignedEmployeeUid: emp ? emp.uid : existing.assignedEmployeeUid,
      assignedEmployeeId: emp ? emp.employeeCode : existing.assignedEmployeeId,
      assignedEmployeeName: emp ? emp.name : existing.assignedEmployeeName,
      assignedEmployeeEmail: emp ? emp.email : existing.assignedEmployeeEmail,
      departmentId: emp ? emp.departmentId : existing.departmentId,
      departmentName: emp ? emp.departmentName : existing.departmentName,
      priority,
      startDate,
      deadline,
      estimatedHours,
      progressPercentage,
      status,
      updatedAt: serverTimestamp(),
      updatedBy: actorUid
    };
    if (supervisorRemarks) patch.supervisorRemarks = supervisorRemarks;
    if (status === "COMPLETED") {
      patch.progressPercentage = 100;
      patch.completionDate = Date.now();
    }
    await updateDoc(doc(state.db, "tasks", existing.id), patch);
    showToast("Task & deadline updated");
  } else {
    if (!emp) throw new Error("Please select an employee.");
    const now = Math.trunc(Date.now());
    const payload = {
      taskCode: `TSK-${Math.floor(1000 + Math.random() * 9000)}`,
      title,
      description,
      assignedEmployeeUid: emp.uid || "",
      assignedEmployeeId: emp.employeeCode,
      assignedEmployeeName: emp.name,
      assignedEmployeeEmail: emp.email,
      departmentId: emp.departmentId,
      departmentName: emp.departmentName,
      priority,
      assignedDate: now,
      startDate,
      deadline,
      estimatedHours,
      actualHours: 0,
      progressPercentage: 0,
      status: "NOT_STARTED",
      attachmentCount: 0,
      demoData: isDemoScope(),
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
      createdBy: actorUid,
      updatedBy: actorUid
    };
    if (supervisorRemarks) payload.supervisorRemarks = supervisorRemarks;
    await addDoc(collection(state.db, "tasks"), payload);
    showToast("Task assigned");
  }
}

async function removeTask(id) {
  if (!confirm("Delete this task?")) return;
  await deleteDoc(doc(state.db, "tasks", id));
  showToast("Task deleted");
}

async function saveSalesTarget(existing, fd) {
  const actorUid = state.user.uid;
  const emp = scoped(state.employees).find((e) => e.id === fd.get("employeeDocId"));
  const startDate = parseIsoToMillis(fd.get("startDate"), false);
  const endDate = parseIsoToMillis(fd.get("endDate"), true);
  if (!startDate || !endDate || endDate < startDate) {
    throw new Error("End Date must be on or after Start Date.");
  }
  const targetSalesAmount = Number(fd.get("targetSalesAmount") || 0);
  const targetQuantity = Number(fd.get("targetQuantity") || 0);
  if (targetSalesAmount <= 0 && targetQuantity <= 0) {
    throw new Error("Target sales amount or quantity must be greater than 0.");
  }

  const productName = fd.get("productName").trim();
  const customerName = fd.get("customerName").trim();
  const reportingFrequency = fd.get("reportingFrequency");
  const status = fd.get("status") || existing?.status || "NOT_STARTED";
  const remarks = fd.get("remarks").trim();

  if (existing) {
    const patch = {
      employeeUid: emp ? emp.uid : existing.employeeUid,
      employeeId: emp ? emp.employeeCode : existing.employeeId,
      employeeName: emp ? emp.name : existing.employeeName,
      employeeEmail: emp ? emp.email : existing.employeeEmail,
      departmentId: emp ? emp.departmentId : existing.departmentId,
      departmentName: emp ? emp.departmentName : existing.departmentName,
      targetQuantity,
      targetSalesAmount,
      startDate,
      endDate,
      reportingFrequency,
      status,
      updatedAt: serverTimestamp(),
      updatedBy: actorUid
    };
    if (productName) patch.productName = productName;
    if (customerName) patch.customerName = customerName;
    if (remarks) patch.remarks = remarks;
    await updateDoc(doc(state.db, "sales_targets", existing.id), patch);
    showToast("Sales target & dates updated");
  } else {
    if (!emp) throw new Error("Please select an employee.");
    const payload = {
      targetCode: `ST-${Math.floor(1000 + Math.random() * 9000)}`,
      employeeUid: emp.uid || "",
      employeeId: emp.employeeCode,
      employeeName: emp.name,
      employeeEmail: emp.email,
      departmentId: emp.departmentId,
      departmentName: emp.departmentName,
      targetQuantity,
      targetSalesAmount,
      actualSalesQuantity: 0,
      actualSalesAmount: 0,
      startDate,
      endDate,
      reportingFrequency,
      status: "NOT_STARTED",
      demoData: isDemoScope(),
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
      createdBy: actorUid,
      updatedBy: actorUid
    };
    if (productName) payload.productName = productName;
    if (customerName) payload.customerName = customerName;
    if (remarks) payload.remarks = remarks;
    await addDoc(collection(state.db, "sales_targets"), payload);
    showToast("Sales target assigned");
  }
}

async function saveProductionTarget(existing, fd) {
  const actorUid = state.user.uid;
  const emp = scoped(state.employees).find((e) => e.id === fd.get("employeeDocId"));
  const startDate = parseIsoToMillis(fd.get("startDate"), false);
  const endDate = parseIsoToMillis(fd.get("endDate"), true);
  if (!startDate || !endDate || endDate < startDate) {
    throw new Error("End Date must be on or after Start Date.");
  }
  const targetProductionQuantity = Number(fd.get("targetProductionQuantity") || 0);
  if (targetProductionQuantity <= 0) {
    throw new Error("Target production quantity must be greater than 0.");
  }
  const productName = fd.get("productName").trim();
  const productCode = fd.get("productCode").trim();
  const productionLine = fd.get("productionLine").trim();
  const shift = fd.get("shift");
  const status = fd.get("status") || existing?.status || "NOT_STARTED";
  const remarks = fd.get("remarks").trim();

  if (existing) {
    const patch = {
      employeeUid: emp ? emp.uid : existing.employeeUid,
      employeeId: emp ? emp.employeeCode : existing.employeeId,
      employeeName: emp ? emp.name : existing.employeeName,
      employeeEmail: emp ? emp.email : existing.employeeEmail,
      departmentId: emp ? emp.departmentId : existing.departmentId,
      departmentName: emp ? emp.departmentName : existing.departmentName,
      productName,
      productCode,
      targetProductionQuantity,
      startDate,
      endDate,
      shift,
      status,
      updatedAt: serverTimestamp(),
      updatedBy: actorUid
    };
    if (productionLine) patch.productionLine = productionLine;
    if (remarks) patch.remarks = remarks;
    await updateDoc(doc(state.db, "production_targets", existing.id), patch);
    showToast("Production target & dates updated");
  } else {
    if (!emp) throw new Error("Please select an employee.");
    const payload = {
      targetCode: `PT-${Math.floor(1000 + Math.random() * 9000)}`,
      employeeUid: emp.uid || "",
      employeeId: emp.employeeCode,
      employeeName: emp.name,
      employeeEmail: emp.email,
      departmentId: emp.departmentId,
      departmentName: emp.departmentName,
      productName,
      productCode,
      targetProductionQuantity,
      actualProductionQuantity: 0,
      rejectedQuantity: 0,
      acceptedQuantity: 0,
      startDate,
      endDate,
      shift,
      status: "NOT_STARTED",
      demoData: isDemoScope(),
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
      createdBy: actorUid,
      updatedBy: actorUid
    };
    if (productionLine) payload.productionLine = productionLine;
    if (remarks) payload.remarks = remarks;
    await addDoc(collection(state.db, "production_targets"), payload);
    showToast("Production target assigned");
  }
}

async function reviewChangeRequest(cr, approved) {
  const remarks = prompt(approved ? "Approval remarks:" : "Rejection reason:", approved ? "Approved via Web Admin" : "Needs review");
  if (remarks === null) return;
  const uid = state.user.uid;
  const batch = writeBatch(state.db);
  batch.update(doc(state.db, "target_change_requests", cr.id), {
    status: approved ? "APPROVED" : "REJECTED",
    reviewedByUid: uid,
    reviewedByName: state.account.displayName || "Admin",
    reviewerRemarks: remarks.trim() || "Reviewed",
    updatedAt: serverTimestamp(),
    updatedBy: uid
  });

  if (approved) {
    const colName = cr.targetType === "SALES"
      ? "sales_targets"
      : cr.targetType === "PRODUCTION"
        ? "production_targets"
        : "tasks";
    const fieldLower = String(cr.requestedField || "").toLowerCase();
    const targetRef = doc(state.db, colName, cr.targetId);
    const parsedDate = parseIsoToMillis(cr.requestedValue, true);
    const parsedNum = Number(String(cr.requestedValue).replace(/[^0-9.]/g, ""));
    if (parsedDate) {
      batch.update(targetRef, {
        [cr.targetType === "TASK" ? "deadline" : "endDate"]: parsedDate,
        updatedAt: serverTimestamp(),
        updatedBy: uid
      });
    } else if (!Number.isNaN(parsedNum) && parsedNum > 0 && !fieldLower.includes("date")) {
      const numField = cr.targetType === "SALES"
        ? "targetSalesAmount"
        : cr.targetType === "PRODUCTION"
          ? "targetProductionQuantity"
          : "estimatedHours";
      batch.update(targetRef, {
        [numField]: parsedNum,
        updatedAt: serverTimestamp(),
        updatedBy: uid
      });
    }
  }
  await batch.commit();
  showToast(approved ? "Change request approved & applied" : "Change request rejected");
}

// --- Modal Openers ---
function openDepartmentModal(dept = null) {
  openModal(
    dept ? `Edit Department (${dept.code})` : "Create Department",
    `
      <div class="field">
        <label>Department Code</label>
        <input name="code" type="text" required value="${escapeHtml(dept?.code || "")}" placeholder="e.g. ENG" ${dept ? "readonly" : ""} />
      </div>
      <div class="field">
        <label>Department Name</label>
        <input name="name" type="text" required value="${escapeHtml(dept?.name || "")}" placeholder="e.g. Engineering" />
      </div>
      <div class="field">
        <label>Head Name</label>
        <input name="headName" type="text" value="${escapeHtml(dept?.headName || "")}" placeholder="Reporting Head" />
      </div>
      <div class="field">
        <label>Head Employee Code</label>
        <input name="headEmployeeId" type="text" value="${escapeHtml(dept?.headEmployeeId || "")}" placeholder="Optional (e.g. NI-SUP-1)" />
      </div>
      <div class="field field-full">
        <label>Status</label>
        <select name="active">
          <option value="true" ${dept?.active !== false ? "selected" : ""}>Active</option>
          <option value="false" ${dept?.active === false ? "selected" : ""}>Inactive</option>
        </select>
      </div>
    `,
    (fd) => saveDepartment(dept, fd)
  );
}

function openEmployeeModal(emp = null) {
  const depts = scoped(state.departments);
  const deptOptions = (depts.length ? depts : [
    { id: "sales", name: "Sales" },
    { id: "production", name: "Production" },
    { id: "quality", name: "Quality Control" },
    { id: "maintenance", name: "Maintenance" },
    { id: "warehouse", name: "Warehouse" },
    { id: "dispatch", name: "Dispatch" },
    { id: "admin", name: "Administration" }
  ]).map((d) => `<option value="${escapeHtml(d.id)}" ${emp?.departmentId === d.id ? "selected" : ""}>${escapeHtml(d.name)}</option>`).join("");

  const catOptions = CATEGORIES.map((c) => `<option value="${escapeHtml(c)}" ${emp?.category === c ? "selected" : ""}>${escapeHtml(c)}</option>`).join("");

  openModal(
    emp ? `Edit Employee (${emp.employeeCode})` : "Create Employee Master Record",
    `
      <div class="field">
        <label>Employee Code</label>
        <input name="employeeCode" type="text" required value="${escapeHtml(emp?.employeeCode || `NI${Math.floor(100 + Math.random() * 900)}`)}" ${emp ? "readonly" : ""} />
      </div>
      <div class="field">
        <label>Full Name</label>
        <input name="name" type="text" required value="${escapeHtml(emp?.name || "")}" />
      </div>
      <div class="field">
        <label>Google Email / Login ID</label>
        <input name="email" type="email" required value="${escapeHtml(emp?.email || "")}" />
      </div>
      <div class="field">
        <label>Mobile Number</label>
        <input name="mobileNumber" type="text" value="${escapeHtml(emp?.mobileNumber || "")}" />
      </div>
      <div class="field">
        <label>Department</label>
        <select name="departmentId">${deptOptions}</select>
      </div>
      <div class="field">
        <label>Designation</label>
        <input name="designation" type="text" required value="${escapeHtml(emp?.designation || "Staff Member")}" />
      </div>
      <div class="field">
        <label>Category</label>
        <select name="category">${catOptions}</select>
      </div>
      <div class="field">
        <label>Reporting Manager</label>
        <input name="reportingManagerName" type="text" value="${escapeHtml(emp?.reportingManagerName || "Vikram Mehta")}" />
      </div>
      <div class="field">
        <label>Date of Joining</label>
        <input name="dateOfJoining" type="date" value="${escapeHtml(emp?.dateOfJoining || toIsoDate(Date.now()))}" />
      </div>
      <div class="field">
        <label>Role</label>
        <select name="role">
          <option value="EMPLOYEE" ${emp?.role === "EMPLOYEE" || !emp ? "selected" : ""}>Employee / Staff</option>
          <option value="DEPARTMENT_ADMIN" ${emp?.role === "DEPARTMENT_ADMIN" ? "selected" : ""}>Department Supervisor</option>
          <option value="SUPER_ADMIN" ${emp?.role === "SUPER_ADMIN" ? "selected" : ""}>Super Admin</option>
        </select>
      </div>
      <div class="field field-full">
        <label>Account Status</label>
        <select name="accountStatus">
          <option value="ACTIVE" ${emp?.accountStatus !== "INACTIVE" ? "selected" : ""}>ACTIVE</option>
          <option value="INACTIVE" ${emp?.accountStatus === "INACTIVE" ? "selected" : ""}>INACTIVE</option>
        </select>
      </div>
    `,
    (fd) => saveEmployee(emp, fd)
  );
}

function employeeSelectOptions(selectedCode, selectedUid) {
  return scoped(state.employees).map((e) => {
    const isSel = (selectedUid && e.uid === selectedUid) || (selectedCode && e.employeeCode === selectedCode);
    return `<option value="${escapeHtml(e.id)}" ${isSel ? "selected" : ""}>${escapeHtml(e.name)} (${escapeHtml(e.employeeCode)} • ${escapeHtml(e.departmentName)})</option>`;
  }).join("");
}

function openTaskModal(task = null) {
  const defaultStart = toIsoDate(task?.startDate || Date.now());
  const defaultDeadline = toIsoDate(task?.deadline || Date.now() + 7 * 86400000);
  openModal(
    task ? `Edit Task (${task.taskCode})` : "Assign New Task",
    `
      <div class="field field-full">
        <label>Assign To Employee</label>
        <select name="employeeDocId" required>${employeeSelectOptions(task?.assignedEmployeeId, task?.assignedEmployeeUid)}</select>
      </div>
      <div class="field field-full">
        <label>Task Title</label>
        <input name="title" type="text" required value="${escapeHtml(task?.title || "")}" />
      </div>
      <div class="field field-full">
        <label>Description</label>
        <textarea name="description" rows="2">${escapeHtml(task?.description || "")}</textarea>
      </div>
      <div class="field">
        <label>Start Date</label>
        <input name="startDate" type="date" required value="${escapeHtml(defaultStart)}" />
      </div>
      <div class="field">
        <label>Target Deadline Date</label>
        <input name="deadline" type="date" required value="${escapeHtml(defaultDeadline)}" />
      </div>
      <div class="field">
        <label>Priority</label>
        <select name="priority">
          ${["LOW", "MEDIUM", "HIGH", "URGENT"].map((p) => `<option value="${p}" ${task?.priority === p ? "selected" : ""}>${p}</option>`).join("")}
        </select>
      </div>
      <div class="field">
        <label>Estimated Hours</label>
        <input name="estimatedHours" type="number" min="1" step="0.5" value="${escapeHtml(task?.estimatedHours ?? 8)}" />
      </div>
      ${task ? `
      <div class="field">
        <label>Status</label>
        <select name="status">
          ${["NOT_STARTED", "IN_PROGRESS", "PENDING_APPROVAL", "COMPLETED", "ON_HOLD", "REJECTED"].map((s) => `<option value="${s}" ${task.status === s ? "selected" : ""}>${s}</option>`).join("")}
        </select>
      </div>
      <div class="field">
        <label>Progress %</label>
        <input name="progressPercentage" type="number" min="0" max="100" value="${escapeHtml(task.progressPercentage ?? 0)}" />
      </div>` : ""}
      <div class="field field-full">
        <label>Supervisor Remarks</label>
        <input name="supervisorRemarks" type="text" value="${escapeHtml(task?.supervisorRemarks || "")}" />
      </div>
    `,
    (fd) => saveTask(task, fd)
  );
}

function openSalesTargetModal(target = null) {
  const defaultStart = toIsoDate(target?.startDate || Date.now());
  const defaultEnd = toIsoDate(target?.endDate || Date.now() + 30 * 86400000);
  openModal(
    target ? `Edit Sales Target (${target.targetCode})` : "Assign Sales Target",
    `
      <div class="field field-full">
        <label>Employee</label>
        <select name="employeeDocId" required>${employeeSelectOptions(target?.employeeId, target?.employeeUid)}</select>
      </div>
      <div class="field">
        <label>Product Name</label>
        <input name="productName" type="text" value="${escapeHtml(target?.productName || "Hydraulic Valves")}" />
      </div>
      <div class="field">
        <label>Customer Name</label>
        <input name="customerName" type="text" value="${escapeHtml(target?.customerName || "")}" />
      </div>
      <div class="field">
        <label>Target Sales Amount (INR)</label>
        <input name="targetSalesAmount" type="number" min="0" step="100" value="${escapeHtml(target?.targetSalesAmount ?? 500000)}" />
      </div>
      <div class="field">
        <label>Target Quantity</label>
        <input name="targetQuantity" type="number" min="0" value="${escapeHtml(target?.targetQuantity ?? 100)}" />
      </div>
      <div class="field">
        <label>Start Date</label>
        <input name="startDate" type="date" required value="${escapeHtml(defaultStart)}" />
      </div>
      <div class="field">
        <label>Target End Date</label>
        <input name="endDate" type="date" required value="${escapeHtml(defaultEnd)}" />
      </div>
      <div class="field">
        <label>Frequency</label>
        <select name="reportingFrequency">
          ${["DAILY", "WEEKLY", "MONTHLY"].map((f) => `<option value="${f}" ${target?.reportingFrequency === f ? "selected" : ""}>${f}</option>`).join("")}
        </select>
      </div>
      <div class="field">
        <label>Status</label>
        <select name="status">
          ${["NOT_STARTED", "IN_PROGRESS", "PENDING_APPROVAL", "COMPLETED", "OVERDUE"].map((s) => `<option value="${s}" ${target?.status === s ? "selected" : ""}>${s}</option>`).join("")}
        </select>
      </div>
      <div class="field field-full">
        <label>Remarks</label>
        <input name="remarks" type="text" value="${escapeHtml(target?.remarks || "")}" />
      </div>
    `,
    (fd) => saveSalesTarget(target, fd)
  );
}

function openProductionTargetModal(target = null) {
  const defaultStart = toIsoDate(target?.startDate || Date.now());
  const defaultEnd = toIsoDate(target?.endDate || Date.now() + 30 * 86400000);
  openModal(
    target ? `Edit Production Target (${target.targetCode})` : "Assign Production Target",
    `
      <div class="field field-full">
        <label>Employee</label>
        <select name="employeeDocId" required>${employeeSelectOptions(target?.employeeId, target?.employeeUid)}</select>
      </div>
      <div class="field">
        <label>Product Name</label>
        <input name="productName" type="text" required value="${escapeHtml(target?.productName || "Precision Flange M12")}" />
      </div>
      <div class="field">
        <label>Product Code</label>
        <input name="productCode" type="text" required value="${escapeHtml(target?.productCode || "PF-M12")}" />
      </div>
      <div class="field">
        <label>Production Line</label>
        <input name="productionLine" type="text" value="${escapeHtml(target?.productionLine || "Line A")}" />
      </div>
      <div class="field">
        <label>Target Quantity (units)</label>
        <input name="targetProductionQuantity" type="number" min="1" required value="${escapeHtml(target?.targetProductionQuantity ?? 5000)}" />
      </div>
      <div class="field">
        <label>Start Date</label>
        <input name="startDate" type="date" required value="${escapeHtml(defaultStart)}" />
      </div>
      <div class="field">
        <label>Target End Date</label>
        <input name="endDate" type="date" required value="${escapeHtml(defaultEnd)}" />
      </div>
      <div class="field">
        <label>Shift</label>
        <select name="shift">
          ${["DAY", "NIGHT", "GENERAL"].map((s) => `<option value="${s}" ${target?.shift === s ? "selected" : ""}>${s}</option>`).join("")}
        </select>
      </div>
      <div class="field">
        <label>Status</label>
        <select name="status">
          ${["NOT_STARTED", "IN_PROGRESS", "PENDING_APPROVAL", "COMPLETED", "OVERDUE"].map((s) => `<option value="${s}" ${target?.status === s ? "selected" : ""}>${s}</option>`).join("")}
        </select>
      </div>
      <div class="field field-full">
        <label>Remarks</label>
        <input name="remarks" type="text" value="${escapeHtml(target?.remarks || "")}" />
      </div>
    `,
    (fd) => saveProductionTarget(target, fd)
  );
}

// --- Rendering ---
function statusPill(status) {
  const s = String(status || "");
  if (["COMPLETED", "ACTIVE", "APPROVED", "SUPER_ADMIN"].includes(s)) return `<span class="pill pill-green">${escapeHtml(s)}</span>`;
  if (["OVERDUE", "REJECTED", "INACTIVE", "URGENT"].includes(s)) return `<span class="pill pill-red">${escapeHtml(s)}</span>`;
  if (["PENDING_APPROVAL", "PENDING", "HIGH", "DEPARTMENT_ADMIN"].includes(s)) return `<span class="pill pill-warn">${escapeHtml(s)}</span>`;
  if (["IN_PROGRESS"].includes(s)) return `<span class="pill pill-teal">${escapeHtml(s)}</span>`;
  return `<span class="pill pill-gray">${escapeHtml(s)}</span>`;
}

function dateHealthPill(endMs, status) {
  if (status === "COMPLETED") return `<span class="pill pill-green">Completed</span>`;
  const diffDays = Math.ceil((Number(endMs) - Date.now()) / 86400000);
  if (diffDays < 0) return `<span class="pill pill-red">Overdue ${Math.abs(diffDays)}d</span>`;
  if (diffDays <= 3) return `<span class="pill pill-warn">Due in ${diffDays}d</span>`;
  return `<span class="pill pill-teal">${diffDays}d left</span>`;
}

function render() {
  if (!state.account) return;

  const depts = scoped(state.departments);
  const emps = scoped(state.employees);
  const sales = scoped(state.salesTargets);
  const prod = scoped(state.productionTargets);
  const tasks = scoped(state.tasks);
  const crs = scoped(state.changeRequests);
  const audits = scoped(state.auditLogs);

  const pendingCount = tasks.filter((t) => t.status === "PENDING_APPROVAL").length +
    crs.filter((c) => c.status === "PENDING").length;
  if (pendingCount > 0) {
    pendingApprovalsBadge.textContent = String(pendingCount);
    pendingApprovalsBadge.classList.remove("hidden");
  } else {
    pendingApprovalsBadge.classList.add("hidden");
  }

  const q = state.search.trim().toLowerCase();

  if (state.section === "overview") {
    pageTitle.textContent = "Operations Overview";
    pageSubtitle.textContent = `${isDemoScope() ? "DEMO DATA" : "Company Live"} • Real-time NI Performance Console`;
    const overdueCount =
      sales.filter((s) => s.status !== "COMPLETED" && s.endDate < Date.now()).length +
      prod.filter((p) => p.status !== "COMPLETED" && p.endDate < Date.now()).length +
      tasks.filter((t) => t.status !== "COMPLETED" && t.deadline < Date.now()).length;

    mainContent.innerHTML = `
      <div class="kpi-grid">
        <div class="kpi-card">
          <div class="kpi-label">Departments</div>
          <div class="kpi-value">${depts.length}</div>
          <div class="kpi-sub">${depts.filter((d) => d.active).length} active units</div>
        </div>
        <div class="kpi-card">
          <div class="kpi-label">Employees Master</div>
          <div class="kpi-value">${emps.length}</div>
          <div class="kpi-sub">${emps.filter((e) => e.accountStatus === "ACTIVE").length} active accounts</div>
        </div>
        <div class="kpi-card">
          <div class="kpi-label">Sales &amp; Production Targets</div>
          <div class="kpi-value">${sales.length + prod.length}</div>
          <div class="kpi-sub">${sales.length} Sales • ${prod.length} Production</div>
        </div>
        <div class="kpi-card">
          <div class="kpi-label">Assigned Tasks</div>
          <div class="kpi-value">${tasks.length}</div>
          <div class="kpi-sub">${tasks.filter((t) => t.status === "COMPLETED").length} completed</div>
        </div>
        <div class="kpi-card">
          <div class="kpi-label">Overdue &amp; Approvals</div>
          <div class="kpi-value" style="color:var(--ni-red);">${overdueCount + pendingCount}</div>
          <div class="kpi-sub">${overdueCount} overdue • ${pendingCount} pending approvals</div>
        </div>
      </div>

      <div class="panel">
        <div class="panel-header">
          <h2>Upcoming &amp; Overdue Target Dates</h2>
          <button class="btn btn-primary btn-sm" id="jumpToTargetsBtn">Manage All Target Dates</button>
        </div>
        ${renderScheduleTable(sales, prod, tasks, q, 10)}
      </div>
    `;
    document.getElementById("jumpToTargetsBtn")?.addEventListener("click", () => {
      switchSection("targets");
    });
    wireScheduleRowButtons();
    return;
  }

  if (state.section === "departments") {
    pageTitle.textContent = "Departments Management";
    pageSubtitle.textContent = "Create, edit, activate/deactivate, or remove organizational departments";
    const filtered = depts.filter((d) => !q || d.name.toLowerCase().includes(q) || d.code.toLowerCase().includes(q) || (d.headName || "").toLowerCase().includes(q));
    mainContent.innerHTML = `
      <div class="panel">
        <div class="panel-header">
          <h2>Departments (${filtered.length})</h2>
          ${isSuperAdmin() ? `<button class="btn btn-primary" id="addDeptBtn">+ Add Department</button>` : ""}
        </div>
        <div class="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Code</th>
                <th>Department Name</th>
                <th>Reporting Head</th>
                <th>Staff Count</th>
                <th>Status</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              ${filtered.length === 0 ? `<tr><td colspan="6" style="text-align:center;color:var(--ni-muted);">No departments found.</td></tr>` : filtered.map((d) => {
                const count = emps.filter((e) => e.departmentId === d.id || e.departmentId === d.code.toLowerCase()).length;
                return `
                  <tr>
                    <td><strong>${escapeHtml(d.code)}</strong></td>
                    <td>${escapeHtml(d.name)}</td>
                    <td>${escapeHtml(d.headName || "-")}</td>
                    <td>${count}</td>
                    <td>${statusPill(d.active ? "ACTIVE" : "INACTIVE")}</td>
                    <td>
                      ${isSuperAdmin() ? `
                        <button class="btn btn-outline btn-sm edit-dept-btn" data-id="${escapeHtml(d.id)}">Edit</button>
                        <button class="btn btn-danger btn-sm del-dept-btn" data-id="${escapeHtml(d.id)}">Delete</button>
                      ` : `<span style="color:var(--ni-muted);">Read Only</span>`}
                    </td>
                  </tr>
                `;
              }).join("")}
            </tbody>
          </table>
        </div>
      </div>
    `;
    document.getElementById("addDeptBtn")?.addEventListener("click", () => openDepartmentModal(null));
    document.querySelectorAll(".edit-dept-btn").forEach((b) => {
      b.addEventListener("click", () => openDepartmentModal(depts.find((d) => d.id === b.dataset.id)));
    });
    document.querySelectorAll(".del-dept-btn").forEach((b) => {
      b.addEventListener("click", () => removeDepartment(b.dataset.id));
    });
    return;
  }

  if (state.section === "employees") {
    pageTitle.textContent = "Employees Master Record";
    pageSubtitle.textContent = "Manage employee profiles, designations, roles, bulk CSV import, and account statuses";
    const filtered = emps.filter((e) =>
      (state.deptFilter === "ALL" || e.departmentId === state.deptFilter) &&
      (!q || e.name.toLowerCase().includes(q) || e.employeeCode.toLowerCase().includes(q) || e.email.toLowerCase().includes(q) || e.designation.toLowerCase().includes(q))
    );
    mainContent.innerHTML = `
      <div class="panel">
        <div class="panel-header">
          <h2>Employees Master (${filtered.length})</h2>
          ${isSuperAdmin() ? `
            <div style="display:flex;gap:8px;flex-wrap:wrap;">
              <button class="btn btn-outline" id="downloadEmpCsvTemplateBtn">CSV Template</button>
              <button class="btn btn-outline" id="importEmpCsvBtn">Import CSV</button>
              <button class="btn btn-primary" id="addEmpBtn">+ Add Employee</button>
            </div>
          ` : ""}
        </div>
        <div class="toolbar">
          <select id="empDeptFilter">
            <option value="ALL">All Departments</option>
            ${depts.map((d) => `<option value="${escapeHtml(d.id)}" ${state.deptFilter === d.id ? "selected" : ""}>${escapeHtml(d.name)}</option>`).join("")}
          </select>
        </div>
        <div class="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Emp ID</th>
                <th>Name</th>
                <th>Email / Login</th>
                <th>Department</th>
                <th>Designation &amp; Category</th>
                <th>Joined</th>
                <th>Role</th>
                <th>Status</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              ${filtered.length === 0 ? `<tr><td colspan="9" style="text-align:center;color:var(--ni-muted);">No matching employees.</td></tr>` : filtered.map((e) => `
                <tr>
                  <td><strong>${escapeHtml(e.employeeCode)}</strong></td>
                  <td>${escapeHtml(e.name)}<br><small style="color:var(--ni-muted);">${escapeHtml(e.mobileNumber || "")}</small></td>
                  <td>${escapeHtml(e.email)}</td>
                  <td>${escapeHtml(e.departmentName)}</td>
                  <td>${escapeHtml(e.designation)}<br><small style="color:var(--ni-muted);">${escapeHtml(e.category)}</small></td>
                  <td>${escapeHtml(e.dateOfJoining || "-")}</td>
                  <td>${statusPill(e.role)}</td>
                  <td>${statusPill(e.accountStatus)}</td>
                  <td>
                    ${isSuperAdmin() ? `
                      <button class="btn btn-outline btn-sm edit-emp-btn" data-id="${escapeHtml(e.id)}">Edit</button>
                      <button class="btn btn-danger btn-sm del-emp-btn" data-id="${escapeHtml(e.id)}">Delete</button>
                    ` : `<span style="color:var(--ni-muted);">View</span>`}
                  </td>
                </tr>
              `).join("")}
            </tbody>
          </table>
        </div>
      </div>
    `;
    document.getElementById("empDeptFilter")?.addEventListener("change", (ev) => {
      state.deptFilter = ev.target.value;
      render();
    });
    document.getElementById("downloadEmpCsvTemplateBtn")?.addEventListener("click", downloadEmployeeCsvTemplate);
    document.getElementById("importEmpCsvBtn")?.addEventListener("click", openEmployeeCsvImportModal);
    document.getElementById("addEmpBtn")?.addEventListener("click", () => openEmployeeModal(null));
    document.querySelectorAll(".edit-emp-btn").forEach((b) => {
      b.addEventListener("click", () => openEmployeeModal(emps.find((e) => e.id === b.dataset.id)));
    });
    document.querySelectorAll(".del-emp-btn").forEach((b) => {
      b.addEventListener("click", () => removeEmployee(b.dataset.id));
    });
    return;
  }

  if (state.section === "tasks") {
    pageTitle.textContent = "Tasks & Deadlines";
    pageSubtitle.textContent = "Assign tasks, adjust start/deadline dates, and verify completed work";
    const filtered = tasks.filter((t) =>
      (state.statusFilter === "ALL" || t.status === state.statusFilter) &&
      (!q || t.taskCode.toLowerCase().includes(q) || t.title.toLowerCase().includes(q) || t.assignedEmployeeName.toLowerCase().includes(q))
    );
    mainContent.innerHTML = `
      <div class="panel">
        <div class="panel-header">
          <h2>Tasks (${filtered.length})</h2>
          <button class="btn btn-primary" id="addTaskBtn">+ Assign Task</button>
        </div>
        <div class="toolbar">
          <select id="taskStatusFilter">
            <option value="ALL">All Statuses</option>
            ${["NOT_STARTED", "IN_PROGRESS", "PENDING_APPROVAL", "COMPLETED", "ON_HOLD", "REJECTED"].map((s) => `<option value="${s}" ${state.statusFilter === s ? "selected" : ""}>${s}</option>`).join("")}
          </select>
        </div>
        <div class="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Code</th>
                <th>Title</th>
                <th>Assigned To</th>
                <th>Priority</th>
                <th>Start Date</th>
                <th>Deadline</th>
                <th>Progress</th>
                <th>Status</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              ${filtered.length === 0 ? `<tr><td colspan="9" style="text-align:center;color:var(--ni-muted);">No matching tasks.</td></tr>` : filtered.map((t) => `
                <tr>
                  <td><strong>${escapeHtml(t.taskCode)}</strong></td>
                  <td>${escapeHtml(t.title)}<br><small style="color:var(--ni-muted);">${escapeHtml(t.departmentName)}</small></td>
                  <td>${escapeHtml(t.assignedEmployeeName)} (${escapeHtml(t.assignedEmployeeId)})</td>
                  <td>${statusPill(t.priority)}</td>
                  <td>${formatDisplayDate(t.startDate)}</td>
                  <td>${formatDisplayDate(t.deadline)}<br>${dateHealthPill(t.deadline, t.status)}</td>
                  <td>${escapeHtml(t.progressPercentage ?? 0)}%</td>
                  <td>${statusPill(t.status)}</td>
                  <td>
                    <button class="btn btn-outline btn-sm edit-task-btn" data-id="${escapeHtml(t.id)}">Edit / Dates</button>
                    <button class="btn btn-danger btn-sm del-task-btn" data-id="${escapeHtml(t.id)}">Delete</button>
                  </td>
                </tr>
              `).join("")}
            </tbody>
          </table>
        </div>
      </div>
    `;
    document.getElementById("taskStatusFilter")?.addEventListener("change", (ev) => {
      state.statusFilter = ev.target.value;
      render();
    });
    document.getElementById("addTaskBtn")?.addEventListener("click", () => openTaskModal(null));
    document.querySelectorAll(".edit-task-btn").forEach((b) => {
      b.addEventListener("click", () => openTaskModal(tasks.find((t) => t.id === b.dataset.id)));
    });
    document.querySelectorAll(".del-task-btn").forEach((b) => {
      b.addEventListener("click", () => removeTask(b.dataset.id));
    });
    return;
  }

  if (state.section === "targets") {
    pageTitle.textContent = "Targets & Target Dates";
    pageSubtitle.textContent = "Manage Sales Targets, Production Targets, Target Start/End Dates, and Change Requests";
    mainContent.innerHTML = `
      <div class="panel">
        <div class="tabs">
          <button class="tab-btn ${state.targetTab === "schedule" ? "active" : ""}" data-tab="schedule">Target Dates Schedule</button>
          <button class="tab-btn ${state.targetTab === "sales" ? "active" : ""}" data-tab="sales">Sales Targets (${sales.length})</button>
          <button class="tab-btn ${state.targetTab === "production" ? "active" : ""}" data-tab="production">Production Targets (${prod.length})</button>
          <button class="tab-btn ${state.targetTab === "requests" ? "active" : ""}" data-tab="requests">Date &amp; Target Requests (${crs.filter((c) => c.status === "PENDING").length})</button>
        </div>
        <div id="targetsTabContent"></div>
      </div>
    `;

    document.querySelectorAll(".tab-btn").forEach((btn) => {
      btn.addEventListener("click", () => {
        state.targetTab = btn.dataset.tab;
        render();
      });
    });

    const container = document.getElementById("targetsTabContent");
    if (state.targetTab === "schedule") {
      container.innerHTML = `
        <div class="panel-header">
          <h2>Unified Target Dates Timeline</h2>
          <div style="display:flex;gap:8px;flex-wrap:wrap;">
            <button class="btn btn-primary btn-sm" id="newSalesBtn">+ Sales Target</button>
            <button class="btn btn-primary btn-sm" id="newProdBtn">+ Production Target</button>
            <button class="btn btn-outline btn-sm" id="newTaskShortcutBtn">+ Task</button>
          </div>
        </div>
        ${renderScheduleTable(sales, prod, tasks, q, 200)}
      `;
      wireScheduleRowButtons();
      document.getElementById("newSalesBtn")?.addEventListener("click", () => openSalesTargetModal(null));
      document.getElementById("newProdBtn")?.addEventListener("click", () => openProductionTargetModal(null));
      document.getElementById("newTaskShortcutBtn")?.addEventListener("click", () => openTaskModal(null));
    } else if (state.targetTab === "sales") {
      const list = sales.filter((s) => !q || s.targetCode.toLowerCase().includes(q) || s.employeeName.toLowerCase().includes(q) || (s.productName || "").toLowerCase().includes(q));
      container.innerHTML = `
        <div class="panel-header">
          <h2>Sales Targets</h2>
          <button class="btn btn-primary btn-sm" id="addSalesBtn">+ Assign Sales Target</button>
        </div>
        <div class="table-wrap">
          <table>
            <thead>
              <tr><th>Code</th><th>Employee</th><th>Product / Customer</th><th>Target</th><th>Actual</th><th>Start Date</th><th>End Date</th><th>Status</th><th>Actions</th></tr>
            </thead>
            <tbody>
              ${list.length === 0 ? `<tr><td colspan="9" style="text-align:center;color:var(--ni-muted);">No sales targets.</td></tr>` : list.map((s) => `
                <tr>
                  <td><strong>${escapeHtml(s.targetCode)}</strong></td>
                  <td>${escapeHtml(s.employeeName)} (${escapeHtml(s.employeeId)})</td>
                  <td>${escapeHtml(s.productName || "Sales Quota")} ${s.customerName ? `• ${escapeHtml(s.customerName)}` : ""}</td>
                  <td>${formatCurrency(s.targetSalesAmount)} (${escapeHtml(s.targetQuantity)} qty)</td>
                  <td>${formatCurrency(s.actualSalesAmount)}</td>
                  <td>${formatDisplayDate(s.startDate)}</td>
                  <td>${formatDisplayDate(s.endDate)}<br>${dateHealthPill(s.endDate, s.status)}</td>
                  <td>${statusPill(s.status)}</td>
                  <td>
                    <button class="btn btn-outline btn-sm edit-sales-btn" data-id="${escapeHtml(s.id)}">Edit / Dates</button>
                    <button class="btn btn-danger btn-sm del-sales-btn" data-id="${escapeHtml(s.id)}">Delete</button>
                  </td>
                </tr>
              `).join("")}
            </tbody>
          </table>
        </div>
      `;
      document.getElementById("addSalesBtn")?.addEventListener("click", () => openSalesTargetModal(null));
      document.querySelectorAll(".edit-sales-btn").forEach((b) => {
        b.addEventListener("click", () => openSalesTargetModal(sales.find((s) => s.id === b.dataset.id)));
      });
      document.querySelectorAll(".del-sales-btn").forEach((b) => {
        b.addEventListener("click", async () => {
          if (!confirm("Delete this sales target?")) return;
          await deleteDoc(doc(state.db, "sales_targets", b.dataset.id));
          showToast("Sales target deleted");
        });
      });
    } else if (state.targetTab === "production") {
      const list = prod.filter((p) => !q || p.targetCode.toLowerCase().includes(q) || p.employeeName.toLowerCase().includes(q) || p.productName.toLowerCase().includes(q));
      container.innerHTML = `
        <div class="panel-header">
          <h2>Production Targets</h2>
          <button class="btn btn-primary btn-sm" id="addProdBtn">+ Assign Production Target</button>
        </div>
        <div class="table-wrap">
          <table>
            <thead>
              <tr><th>Code</th><th>Employee</th><th>Product &amp; Line</th><th>Target Qty</th><th>Accepted / Rej</th><th>Start Date</th><th>End Date</th><th>Status</th><th>Actions</th></tr>
            </thead>
            <tbody>
              ${list.length === 0 ? `<tr><td colspan="9" style="text-align:center;color:var(--ni-muted);">No production targets.</td></tr>` : list.map((p) => `
                <tr>
                  <td><strong>${escapeHtml(p.targetCode)}</strong></td>
                  <td>${escapeHtml(p.employeeName)} (${escapeHtml(p.employeeId)})</td>
                  <td>${escapeHtml(p.productName)} (${escapeHtml(p.productCode)}) • ${escapeHtml(p.shift)}</td>
                  <td>${escapeHtml(p.targetProductionQuantity)}</td>
                  <td>${escapeHtml(p.acceptedQuantity)} / ${escapeHtml(p.rejectedQuantity)}</td>
                  <td>${formatDisplayDate(p.startDate)}</td>
                  <td>${formatDisplayDate(p.endDate)}<br>${dateHealthPill(p.endDate, p.status)}</td>
                  <td>${statusPill(p.status)}</td>
                  <td>
                    <button class="btn btn-outline btn-sm edit-prod-btn" data-id="${escapeHtml(p.id)}">Edit / Dates</button>
                    <button class="btn btn-danger btn-sm del-prod-btn" data-id="${escapeHtml(p.id)}">Delete</button>
                  </td>
                </tr>
              `).join("")}
            </tbody>
          </table>
        </div>
      `;
      document.getElementById("addProdBtn")?.addEventListener("click", () => openProductionTargetModal(null));
      document.querySelectorAll(".edit-prod-btn").forEach((b) => {
        b.addEventListener("click", () => openProductionTargetModal(prod.find((p) => p.id === b.dataset.id)));
      });
      document.querySelectorAll(".del-prod-btn").forEach((b) => {
        b.addEventListener("click", async () => {
          if (!confirm("Delete this production target?")) return;
          await deleteDoc(doc(state.db, "production_targets", b.dataset.id));
          showToast("Production target deleted");
        });
      });
    } else {
      container.innerHTML = `
        <div class="table-wrap">
          <table>
            <thead>
              <tr><th>Type</th><th>Target</th><th>Employee</th><th>Field</th><th>Requested Change</th><th>Reason</th><th>Status</th><th>Actions</th></tr>
            </thead>
            <tbody>
              ${crs.length === 0 ? `<tr><td colspan="8" style="text-align:center;color:var(--ni-muted);">No target change requests.</td></tr>` : crs.map((c) => `
                <tr>
                  <td>${escapeHtml(c.targetType)}</td>
                  <td>${escapeHtml(c.targetTitle)}</td>
                  <td>${escapeHtml(c.employeeName)} (${escapeHtml(c.employeeId)})</td>
                  <td>${escapeHtml(c.requestedField)}</td>
                  <td>${escapeHtml(c.currentValue)} &rarr; <strong>${escapeHtml(c.requestedValue)}</strong></td>
                  <td>${escapeHtml(c.reason)}</td>
                  <td>${statusPill(c.status)}</td>
                  <td>
                    ${c.status === "PENDING" ? `
                      <button class="btn btn-success btn-sm approve-cr-btn" data-id="${escapeHtml(c.id)}">Approve</button>
                      <button class="btn btn-danger btn-sm reject-cr-btn" data-id="${escapeHtml(c.id)}">Reject</button>
                    ` : escapeHtml(c.reviewerRemarks || "-")}
                  </td>
                </tr>
              `).join("")}
            </tbody>
          </table>
        </div>
      `;
      document.querySelectorAll(".approve-cr-btn").forEach((b) => {
        b.addEventListener("click", () => reviewChangeRequest(crs.find((c) => c.id === b.dataset.id), true));
      });
      document.querySelectorAll(".reject-cr-btn").forEach((b) => {
        b.addEventListener("click", () => reviewChangeRequest(crs.find((c) => c.id === b.dataset.id), false));
      });
    }
    return;
  }

  if (state.section === "audit") {
    pageTitle.textContent = "Audit Logs";
    pageSubtitle.textContent = "Immutable history of employee, progress, and change request actions";
    const list = audits.filter((a) => !q || (a.actorName || "").toLowerCase().includes(q) || (a.entityType || "").toLowerCase().includes(q) || (a.updatedValue || "").toLowerCase().includes(q));
    mainContent.innerHTML = `
      <div class="panel">
        <div class="table-wrap">
          <table>
            <thead>
              <tr><th>Entity</th><th>Action</th><th>Field</th><th>Change</th><th>Actor</th></tr>
            </thead>
            <tbody>
              ${list.length === 0 ? `<tr><td colspan="5" style="text-align:center;color:var(--ni-muted);">No audit logs found.</td></tr>` : list.slice(0, 150).map((a) => `
                <tr>
                  <td><strong>${escapeHtml(a.entityType)}</strong></td>
                  <td>${escapeHtml(a.action)}</td>
                  <td>${escapeHtml(a.fieldChanged)}</td>
                  <td>${escapeHtml(a.originalValue || "-")} &rarr; ${escapeHtml(a.updatedValue || "-")}</td>
                  <td>${escapeHtml(a.actorName)} (${escapeHtml(a.employeeId)})</td>
                </tr>
              `).join("")}
            </tbody>
          </table>
        </div>
      </div>
    `;
  }
}

function renderScheduleTable(sales, prod, tasks, q, limit) {
  const rows = [
    ...sales.map((s) => ({
      kind: "SALES",
      id: s.id,
      code: s.targetCode,
      title: s.productName || "Sales Target",
      employee: `${s.employeeName} (${s.employeeId})`,
      department: s.departmentName,
      start: s.startDate,
      end: s.endDate,
      status: s.status
    })),
    ...prod.map((p) => ({
      kind: "PRODUCTION",
      id: p.id,
      code: p.targetCode,
      title: `${p.productName} (${p.productCode})`,
      employee: `${p.employeeName} (${p.employeeId})`,
      department: p.departmentName,
      start: p.startDate,
      end: p.endDate,
      status: p.status
    })),
    ...tasks.map((t) => ({
      kind: "TASK",
      id: t.id,
      code: t.taskCode,
      title: t.title,
      employee: `${t.assignedEmployeeName} (${t.assignedEmployeeId})`,
      department: t.departmentName,
      start: t.startDate,
      end: t.deadline,
      status: t.status
    }))
  ].filter((r) => !q || r.code.toLowerCase().includes(q) || r.title.toLowerCase().includes(q) || r.employee.toLowerCase().includes(q) || r.department.toLowerCase().includes(q))
    .sort((a, b) => Number(a.end || 0) - Number(b.end || 0))
    .slice(0, limit);

  return `
    <div class="table-wrap">
      <table>
        <thead>
          <tr><th>Type</th><th>Code &amp; Title</th><th>Assigned To</th><th>Department</th><th>Start Date</th><th>End / Deadline</th><th>Schedule</th><th>Actions</th></tr>
        </thead>
        <tbody>
          ${rows.length === 0 ? `<tr><td colspan="8" style="text-align:center;color:var(--ni-muted);">No target dates scheduled.</td></tr>` : rows.map((r) => `
            <tr>
              <td><span class="pill pill-gray">${escapeHtml(r.kind)}</span></td>
              <td><strong>${escapeHtml(r.code)}</strong> • ${escapeHtml(r.title)}</td>
              <td>${escapeHtml(r.employee)}</td>
              <td>${escapeHtml(r.department)}</td>
              <td>${formatDisplayDate(r.start)}</td>
              <td>${formatDisplayDate(r.end)}</td>
              <td>${dateHealthPill(r.end, r.status)}</td>
              <td><button class="btn btn-outline btn-sm schedule-edit-btn" data-kind="${escapeHtml(r.kind)}" data-id="${escapeHtml(r.id)}">Edit Dates</button></td>
            </tr>
          `).join("")}
        </tbody>
      </table>
    </div>
  `;
}

function wireScheduleRowButtons() {
  document.querySelectorAll(".schedule-edit-btn").forEach((btn) => {
    btn.addEventListener("click", () => {
      const { kind, id } = btn.dataset;
      if (kind === "SALES") openSalesTargetModal(state.salesTargets.find((s) => s.id === id));
      else if (kind === "PRODUCTION") openProductionTargetModal(state.productionTargets.find((p) => p.id === id));
      else openTaskModal(state.tasks.find((t) => t.id === id));
    });
  });
}

function switchSection(section) {
  state.section = section;
  document.querySelectorAll(".nav-btn").forEach((b) => {
    b.classList.toggle("active", b.dataset.section === section);
  });
  render();
}

// --- Event Wiring ---
document.querySelectorAll(".nav-btn").forEach((btn) => {
  btn.addEventListener("click", () => switchSection(btn.dataset.section));
});

document.querySelectorAll(".scope-btn").forEach((btn) => {
  btn.addEventListener("click", () => {
    state.scope = btn.dataset.scope;
    document.querySelectorAll(".scope-btn").forEach((b) => b.classList.toggle("active", b.dataset.scope === state.scope));
    render();
  });
});

globalSearchInput.addEventListener("input", (e) => {
  state.search = e.target.value;
  render();
});

openFirebaseConfigBtn.addEventListener("click", openFirebaseConfigModal);
editConfigFromShellBtn.addEventListener("click", openFirebaseConfigModal);

googleSignInBtn.addEventListener("click", async () => {
  if (!state.auth) {
    openFirebaseConfigModal();
    return;
  }
  showAuthError("");
  try {
    const provider = new GoogleAuthProvider();
    await signInWithPopup(state.auth, provider);
  } catch (err) {
    showAuthError(err?.message || "Google Sign-In failed.");
  }
});

signOutBtn.addEventListener("click", async () => {
  if (state.auth) await signOut(state.auth);
});

initFirebase();
