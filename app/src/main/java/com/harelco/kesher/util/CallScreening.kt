package com.harelco.kesher.util

import android.app.role.RoleManager
import android.content.Context
import android.os.Build

/**
 * Whether Kesher is the phone's call screener right now. Without this role the blocklist is a
 * list and nothing more: the platform never binds the service.
 */
fun isCallScreener(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
    val manager = context.getSystemService(RoleManager::class.java) ?: return false
    return manager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) &&
        manager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
}
