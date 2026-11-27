package com.example.domain

enum class AppLanguage(val code: String, val displayName: String) {
    ENGLISH("en", "English"),
    HINDI("hi", "हिन्दी (Hindi)"),
    PUNJABI("pa", "ਪੰਜਾਬੀ (Punjabi)");

    companion object {
        fun fromCode(code: String): AppLanguage = entries.firstOrNull { it.code == code } ?: ENGLISH
    }
}

data class LocalizedLabels(
    val orgName: String,
    val appTitle: String,
    val welcomeBack: String,
    val updateDailyProgress: String,
    val dashboard: String,
    val myTargets: String,
    val myTasks: String,
    val reports: String,
    val profile: String,
    val employees: String,
    val targetMgmt: String,
    val settings: String
)

object AppStrings {
    fun forLanguage(lang: AppLanguage): LocalizedLabels = when (lang) {
        AppLanguage.ENGLISH -> LocalizedLabels(
            orgName = "NATIONAL INDUSTRIES",
            appTitle = "NI Performance Tracker",
            welcomeBack = "Welcome back",
            updateDailyProgress = "UPDATE DAILY PROGRESS",
            dashboard = "Dashboard",
            myTargets = "My Targets",
            myTasks = "My Tasks",
            reports = "Reports",
            profile = "Profile",
            employees = "Employees",
            targetMgmt = "Targets",
            settings = "Settings"
        )
        AppLanguage.HINDI -> LocalizedLabels(
            orgName = "नेशनल इंडस्ट्रीज",
            appTitle = "NI परफॉर्मेंस ट्रैकर",
            welcomeBack = "स्वागत है",
            updateDailyProgress = "दैनिक प्रगति अपडेट करें",
            dashboard = "डैशबोर्ड",
            myTargets = "मेरे लक्ष्य",
            myTasks = "मेरे कार्य",
            reports = "रिपोर्ट",
            profile = "प्रोफ़ाइल",
            employees = "कर्मचारी",
            targetMgmt = "लक्ष्य प्रबंधन",
            settings = "सेटिंग्स"
        )
        AppLanguage.PUNJABI -> LocalizedLabels(
            orgName = "ਨੈਸ਼ਨਲ ਇੰਡਸਟਰੀਜ਼",
            appTitle = "NI ਪਰਫਾਰਮੈਂਸ ਟਰੈਕਰ",
            welcomeBack = "ਜੀ ਆਇਆਂ ਨੂੰ",
            updateDailyProgress = "ਰੋਜ਼ਾਨਾ ਪ੍ਰਗਤੀ ਅਪਡੇਟ ਕਰੋ",
            dashboard = "ਡੈਸ਼ਬੋਰਡ",
            myTargets = "ਮੇਰੇ ਟੀਚੇ",
            myTasks = "ਮੇਰੇ ਕੰਮ",
            reports = "ਰਿਪੋਰਟਾਂ",
            profile = "ਪ੍ਰੋਫਾਈਲ",
            employees = "ਕਰਮਚਾਰੀ",
            targetMgmt = "ਟੀਚੇ",
            settings = "ਸੈਟਿੰਗਾਂ"
        )
    }
}
