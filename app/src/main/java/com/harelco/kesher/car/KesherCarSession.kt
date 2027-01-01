package com.harelco.kesher.car

import android.content.Intent
import androidx.car.app.Screen
import androidx.car.app.Session

/** One car session: the host asks for the root screen, everything else is pushed. */
class KesherCarSession : Session() {
    override fun onCreateScreen(intent: Intent): Screen {
        // Everything the car draws comes from one snapshot taken at the first load. A car session
        // usually starts right after the phone was used to change something - a favorite, a label,
        // a new contact - so a session that reused the old snapshot showed a driver yesterday's
        // list for the whole process lifetime. Drop it and let the first template reload.
        CarData.reset()
        runCatching {
            CarLog.sessionStart(
                carContext,
                carContext.carAppApiLevel,
                carContext.hostInfo?.packageName,
                null,
            )
        }
        return CarMainScreen(carContext)
    }
}
