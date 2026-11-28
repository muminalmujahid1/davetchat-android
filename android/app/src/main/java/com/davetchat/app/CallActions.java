package com.davetchat.app;

import android.content.Context;
import android.content.Intent;

import org.json.JSONObject;

/** কল ধরা/কাটার সিদ্ধান্ত: অ্যাপ চালু থাকলে সরাসরি JS-কে জানায়, নইলে অ্যাপ খুলে জানায়। */
final class CallActions {
    private CallActions() {}

    static void answer(Context c, String callId) {
        NotifHelper.cancelCall(c);
        if (AppState.pageReady && AppState.web != null && AppState.web.get() != null) {
            AppState.js("window.__davetCallAction&&window.__davetCallAction('answer'," + JSONObject.quote(callId) + ")");
        }
        // কল-স্ক্রিন সামনে আনতে সবসময় অ্যাপ খুলি (লক থাকলে লক-স্ক্রিনের ওপরেই খুলবে)
        c.startActivity(NotifHelper.mainIntent(c, "answer", callId, null));
    }

    static void decline(Context c, String callId) {
        NotifHelper.cancelCall(c);
        if (AppState.pageReady && AppState.web != null && AppState.web.get() != null) {
            // অ্যাপ ব্যাকগ্রাউন্ডে চালু আছে: স্ক্রিনে কিছু না দেখিয়ে চুপচাপ কেটে দিই
            AppState.js("window.__davetCallAction&&window.__davetCallAction('decline'," + JSONObject.quote(callId) + ")");
        } else {
            // অ্যাপ বন্ধ: অ্যাপ খুলে কেটে আবার পেছনে পাঠাবে (কল কাটার তথ্য Firebase-এ লিখতে অ্যাপ লাগে)
            c.startActivity(NotifHelper.mainIntent(c, "decline", callId, null));
        }
    }
}
