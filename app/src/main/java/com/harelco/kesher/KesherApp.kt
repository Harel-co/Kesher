package com.harelco.kesher

import android.app.Application
import com.harelco.kesher.data.CallLogRepository
import com.harelco.kesher.data.ContactRepository
import com.harelco.kesher.data.PrefsStore

/** Holds the repositories for the lifetime of the process. */
class KesherApp : Application() {
    val contacts: ContactRepository by lazy { ContactRepository(this) }
    val callLog: CallLogRepository by lazy { CallLogRepository(this) }
    val prefs: PrefsStore by lazy { PrefsStore(this) }
}
