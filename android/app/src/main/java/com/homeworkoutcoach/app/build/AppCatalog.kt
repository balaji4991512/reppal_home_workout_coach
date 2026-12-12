package com.homeworkoutcoach.app.build

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.provider.MediaStore
import android.provider.Telephony
import android.telecom.TelecomManager
import com.homeworkoutcoach.engine.EssentialApps

/** The apps on this phone's home screen, and which of them are essential (left open unless the user blocks them). */
object AppCatalog {
    /** Every app with a home-screen icon, except Wick, with the category its developer declared. */
    fun launchable(context: Context): Map<String, EssentialApps.Category> {
        val pm = context.packageManager
        return pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { it.activityInfo.packageName }.distinct().filter { it != context.packageName }
            .associateWith { pkg -> category(runCatching { pm.getApplicationInfo(pkg, 0).category }.getOrDefault(ApplicationInfo.CATEGORY_UNDEFINED)) }
    }

    /** The packages holding the phone's own roles: the dialer, messages, home screen and camera. */
    fun roles(context: Context): Set<String> {
        val pm = context.packageManager
        fun handler(intent: Intent) = pm.resolveActivity(intent, 0)?.activityInfo?.packageName
        return setOfNotNull(
            runCatching { (context.getSystemService(Context.TELECOM_SERVICE) as TelecomManager).defaultDialerPackage }.getOrNull(),
            runCatching { Telephony.Sms.getDefaultSmsPackage(context) }.getOrNull(),
            handler(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)),
            handler(Intent(MediaStore.ACTION_IMAGE_CAPTURE)),
        ) - "android"
    }

    fun isEssential(context: Context, pkg: String, roles: Set<String> = roles(context)): Boolean {
        val cat = category(runCatching { context.packageManager.getApplicationInfo(pkg, 0).category }.getOrDefault(ApplicationInfo.CATEGORY_UNDEFINED))
        return EssentialApps.isEssential(pkg, cat, roles)
    }

    /** What to block when nothing has been chosen: everything on the home screen except the essentials. */
    fun defaultBlocked(context: Context): List<String> = EssentialApps.defaultBlocked(launchable(context), roles(context))

    private fun category(c: Int) = when (c) {
        ApplicationInfo.CATEGORY_PRODUCTIVITY -> EssentialApps.Category.PRODUCTIVITY
        ApplicationInfo.CATEGORY_MAPS -> EssentialApps.Category.MAPS
        ApplicationInfo.CATEGORY_ACCESSIBILITY -> EssentialApps.Category.ACCESSIBILITY
        else -> EssentialApps.Category.OTHER
    }
}
