package eu.calande.horloge;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Ouvre l'horloge quand l'écran démarre. */
public class DemarrageReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        Intent ouvrir = new Intent(context, MainActivity.class);
        ouvrir.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try { context.startActivity(ouvrir); } catch (Exception ignore) { }
    }
}
