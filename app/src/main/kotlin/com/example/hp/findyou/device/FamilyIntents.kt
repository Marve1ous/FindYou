package com.example.hp.findyou.device

import android.content.Intent
import android.net.Uri
import android.provider.CallLog

object FamilyIntents {
    // Let the device owner review their records in the system apps. No data is returned.
    fun calls(): Intent = Intent(Intent.ACTION_VIEW).setType(CallLog.Calls.CONTENT_TYPE)

    fun messages(): Intent =
        Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING)

    fun dial(number: String): Intent =
        Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null))

    fun sms(number: String, body: String): Intent =
        Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", number, null))
            .putExtra("sms_body", body)
}
