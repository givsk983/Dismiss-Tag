package io.github.appprivacyprofile;

import android.content.Context;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

final class RealLocationRequest implements LocationListener {
    private static final long MAX_CACHE_AGE = TimeUnit.SECONDS.toNanos(15);
    private final LocationManager manager;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Consumer<Location> result;
    private final Runnable timeout = () -> finish(null);
    private boolean waiting;

    RealLocationRequest(Context context, Consumer<Location> result) {
        manager = context.getSystemService(LocationManager.class);
        this.result = result;
    }

    void start() {
        waiting = true;
        List<String> providers = manager.getProviders(true);
        long oldest = SystemClock.elapsedRealtimeNanos() - MAX_CACHE_AGE;
        Location recent = null;
        for (String provider : providers) {
            try {
                Location location = manager.getLastKnownLocation(provider);
                if (isReal(location) && location.getElapsedRealtimeNanos() >= oldest
                        && (recent == null || location.getElapsedRealtimeNanos() > recent.getElapsedRealtimeNanos())) {
                    recent = location;
                }
            } catch (SecurityException | IllegalArgumentException ignored) {
                // A provider can require precise location or disappear while the request is set up.
            }
        }
        if (recent != null) {
            finish(recent);
            return;
        }

        boolean listening = false;
        for (String provider : providers) {
            try {
                manager.requestLocationUpdates(provider, 1000, 0, this, Looper.getMainLooper());
                listening = true;
            } catch (SecurityException | IllegalArgumentException ignored) {
                // Other providers can still return a valid fix.
            }
        }
        if (listening) main.postDelayed(timeout, 20000);
        else finish(null);
    }

    void cancel() {
        if (!waiting) return;
        waiting = false;
        main.removeCallbacks(timeout);
        try {
            manager.removeUpdates(this);
        } catch (SecurityException ignored) {
            // Android can revoke the location permission while the dialog is open.
        }
    }

    private void finish(Location location) {
        if (!waiting) return;
        cancel();
        result.accept(location);
    }

    @Override public void onLocationChanged(Location location) {
        if (isReal(location) && location.getElapsedRealtimeNanos() >= SystemClock.elapsedRealtimeNanos() - MAX_CACHE_AGE) {
            finish(location);
        }
    }

    @SuppressWarnings("deprecation")
    private static boolean isReal(Location location) {
        return location != null && !(Build.VERSION.SDK_INT >= 31 ? location.isMock() : location.isFromMockProvider());
    }

    @Override public void onStatusChanged(String provider, int status, Bundle extras) {}
    @Override public void onProviderEnabled(String provider) {}
    @Override public void onProviderDisabled(String provider) {}
}
