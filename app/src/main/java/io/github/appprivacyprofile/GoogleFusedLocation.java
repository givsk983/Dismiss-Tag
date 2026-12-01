package io.github.appprivacyprofile;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;

import com.google.android.gms.common.ConnectionResult;
import com.google.android.gms.common.GoogleApiAvailabilityLight;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;

import java.io.IOException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

final class GoogleFusedLocation {
    private final FusedLocationProviderClient client;

    GoogleFusedLocation(Context context) {
        client = LocationServices.getFusedLocationProviderClient(context);
    }

    static boolean available(Context context) {
        return GoogleApiAvailabilityLight.getInstance().isGooglePlayServicesAvailable(context)
                == ConnectionResult.SUCCESS;
    }

    static boolean hasLocationPermission(Context context) {
        return context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    void setMockMode(boolean enabled) throws IOException {
        await(client.setMockMode(enabled));
    }

    void publish(Location location) throws IOException {
        await(client.setMockLocation(location));
    }

    Task<Location> lastLocation() {
        return client.getLastLocation();
    }

    private static void await(Task<Void> operation) throws IOException {
        try {
            Tasks.await(operation, 3, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Google Play 定位操作已中断。", e);
        } catch (ExecutionException | TimeoutException e) {
            throw new IOException("Google Play 未确认模拟定位操作。", e);
        }
    }
}
