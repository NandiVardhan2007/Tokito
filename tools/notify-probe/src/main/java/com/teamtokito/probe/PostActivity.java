package com.teamtokito.probe;

import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.os.Bundle;

/**
 * Posts notifications for testing. Extras: title, text, count (default 1), delay_ms between posts (default 1500).
 * Each text gets " Ref n" appended so Tokito's duplicate check does not drop repeats.
 *   adb shell am start -n com.teamtokito.probe/.PostActivity --es title "KSEB" --es text "Your power will be disconnected tonight" --ei count 5
 */
public class PostActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        final String title = getIntent().getStringExtra("title") == null ? "Probe" : getIntent().getStringExtra("title");
        final String text = getIntent().getStringExtra("text") == null ? "Hello" : getIntent().getStringExtra("text");
        final int count = getIntent().getIntExtra("count", 1);
        final long delay = getIntent().getIntExtra("delay_ms", 1500);
        // "msg" is a person writing; anything else is an app speaking for itself
        final String category = getIntent().hasExtra("category") ? getIntent().getStringExtra("category") : Notification.CATEGORY_MESSAGE;
        final NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("probe", "probe", NotificationManager.IMPORTANCE_DEFAULT));
        new Thread(() -> {
            for (int i = 1; i <= count; i++) {
                String body = text + " Ref " + i;
                nm.notify(i, new Notification.Builder(this, "probe").setSmallIcon(android.R.drawable.ic_dialog_info)
                        .setCategory(category).setContentTitle(title + " " + i).setContentText(body)
                        .setStyle(new Notification.BigTextStyle().bigText(body)).build());
                try { Thread.sleep(delay); } catch (InterruptedException e) { break; }
            }
            finish();
        }).start();
    }
}
