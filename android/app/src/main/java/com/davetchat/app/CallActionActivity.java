package com.davetchat.app;

import android.app.Activity;
import android.os.Bundle;

/** Notification-এর "ধরুন/কাটুন" বোতাম এখানে আসে। কোনো স্ক্রিন দেখায় না, কাজ সেরে বন্ধ হয়ে যায়। */
public class CallActionActivity extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        String act = getIntent().getStringExtra("act");
        String id = getIntent().getStringExtra("callId");
        if (id == null) id = "";
        if ("answer".equals(act)) CallActions.answer(this, id);
        else CallActions.decline(this, id);
        finish();
    }
}
