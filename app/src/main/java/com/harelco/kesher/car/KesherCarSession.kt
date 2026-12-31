package com.harelco.kesher.car

import android.content.Intent
import androidx.car.app.Screen
import androidx.car.app.Session

/** One car session: the host asks for the root screen, everything else is pushed. */
class KesherCarSession : Session() {
    override fun onCreateScreen(intent: Intent): Screen {
        runCatching {
            CarLog.sessionStart(
                carContext,
                carContext.carAppApiLevel,
                carContext.hostInfo?.packageName,
                null,
            )
        }
        return CarHomeScreen(carContext)
    }
}
