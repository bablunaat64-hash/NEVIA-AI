package com.rupnath.nevia

import android.app.Activity
import android.content.Intent

// power बटन से आती है: Live चालू या बंद करके तुरंत हट जाती है
class AssistActivity : Activity() {

    override fun onResume() {
        super.onResume()
        when {
            NeviaOverlayService.liveOn -> NeviaOverlayService.finishLive()
            hasMicPermission(this) && NeviaKey.load(this) != null ->
                NeviaOverlayService.start(this)
            // mic या key न हो तो ऐप खोलनी पड़ेगी
            else -> startActivity(
                Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
        finish()
    }
}
