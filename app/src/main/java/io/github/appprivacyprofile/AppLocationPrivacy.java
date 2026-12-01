package io.github.appprivacyprofile;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.content.Intent;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.NetworkCapabilities;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Bundle;
import android.telephony.CellInfo;
import android.telephony.TelephonyManager;
import android.util.Log;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

import io.github.libxposed.api.XposedInterface.Chain;

final class AppLocationPrivacy {
    private final PrivacyModule module;

    AppLocationPrivacy(PrivacyModule module) {
        this.module = module;
    }

    void install(ClassLoader appLoader) {
        filterLocation(appLoader);
        hideWifiScans();
        hideCells();
        module.intercept(BluetoothAdapter.class, chain -> false, "startDiscovery", "startLeScan");
        module.intercept(BluetoothLeScanner.class, chain ->
                        ((Method) chain.getExecutable()).getReturnType() == int.class
                                ? ScanCallback.SCAN_FAILED_FEATURE_UNSUPPORTED : null,
                "startScan");
    }

    private void filterLocation(ClassLoader appLoader) {
        module.hook(LocationManager.class, (chain, value) -> mockOnly(value), "getLastKnownLocation");
        module.intercept(LocationManager.class, chain -> false,
                "addNmeaListener", "registerGnssMeasurementsCallback", "registerGnssNavigationMessageCallback");
        module.intercept(LocationManager.class, AppLocationPrivacy::filterCurrentLocation, "getCurrentLocation");
        Class<?> currentTransport = PrivacyModule.frameworkClass("android.location.LocationManager$LocationListenerTransport");
        filterListenerTransport(currentTransport);
        filterListenerTransport(PrivacyModule.frameworkClass("android.location.LocationManager$ListenerTransport"));
        // Android 11 also uses this callback object as the original registration key.
        module.hook(currentTransport, (chain, value) -> value instanceof MockLocationListener
                ? ((MockLocationListener) value).delegate : value, "getKey");
        module.hook(Intent.class, AppLocationPrivacy::filterLocationExtra,
                "getParcelableExtra", "getParcelableArrayExtra");
        module.hook(Bundle.class, AppLocationPrivacy::filterLocationExtra, "getParcelable", "getParcelableArray");

        Class<?> fusedResult = PrivacyModule.findClass("com.google.android.gms.location.LocationResult", appLoader);
        module.hook(fusedResult, (chain, value) -> mockOnly(value), "getLastLocation");
        module.hook(fusedResult, (chain, value) -> value instanceof List<?> ? mockLocations((List<?>) value) : value,
                "getLocations");
    }

    @SuppressWarnings("deprecation")
    private static Location mockOnly(Object value) {
        if (!(value instanceof Location)) return null;
        Location location = (Location) value;
        return (Build.VERSION.SDK_INT >= 31 ? location.isMock() : location.isFromMockProvider()) ? location : null;
    }

    private static List<Location> mockLocations(List<?> locations) {
        List<Location> result = new ArrayList<>(locations.size());
        for (Object value : locations) {
            Location location = mockOnly(value);
            if (location != null) result.add(location);
        }
        return result;
    }

    @SuppressWarnings("unchecked")
    private static Object filterCurrentLocation(Chain chain) throws Throwable {
        Object[] args = chain.getArgs().toArray();
        int last = args.length - 1;
        if (!(args[last] instanceof Consumer<?>)) return chain.proceed();
        Consumer<Location> callback = (Consumer<Location>) args[last];
        args[last] = (Consumer<Location>) location -> callback.accept(mockOnly(location));
        return chain.proceed(args);
    }

    private void filterListenerTransport(Class<?> transport) {
        if (transport == null) return;
        try {
            for (Constructor<?> constructor : transport.getDeclaredConstructors()) {
                int index = java.util.Arrays.asList(constructor.getParameterTypes()).indexOf(LocationListener.class);
                if (index < 0) continue;
                module.hook(constructor).intercept(chain -> {
                    Object listener = chain.getArg(index);
                    if (listener == null || listener instanceof MockLocationListener) return chain.proceed();
                    Object[] args = chain.getArgs().toArray();
                    args[index] = new MockLocationListener((LocationListener) listener);
                    return chain.proceed(args);
                });
            }
        } catch (RuntimeException | LinkageError e) {
            module.log(Log.WARN, "AppPrivacyProfile", "无法过滤系统定位监听 " + transport.getName());
        }
    }

    private static final class MockLocationListener implements LocationListener {
        private final LocationListener delegate;

        MockLocationListener(LocationListener delegate) {
            this.delegate = delegate;
        }

        @Override public void onLocationChanged(Location location) {
            if (mockOnly(location) != null) delegate.onLocationChanged(location);
        }

        @Override public void onLocationChanged(List<Location> locations) {
            if (Build.VERSION.SDK_INT < 31) return;
            List<Location> allowed = mockLocations(locations);
            if (!allowed.isEmpty()) delegate.onLocationChanged(allowed);
        }

        @Override public void onFlushComplete(int requestCode) {
            if (Build.VERSION.SDK_INT >= 31) delegate.onFlushComplete(requestCode);
        }

        @Override public void onProviderEnabled(String provider) {
            delegate.onProviderEnabled(provider);
        }

        @Override public void onProviderDisabled(String provider) {
            delegate.onProviderDisabled(provider);
        }

        @Override @SuppressWarnings("deprecation")
        public void onStatusChanged(String provider, int status, Bundle extras) {
            delegate.onStatusChanged(provider, status, extras);
        }
    }

    private static Object filterLocationExtra(Chain chain, Object value) {
        if (value instanceof Location && LocationManager.KEY_LOCATION_CHANGED.equals(chain.getArg(0))) {
            return mockOnly(value);
        }
        // Android's pending-intent batches use the "locations" extra.
        if (value instanceof Location[] && "locations".equals(chain.getArg(0))) {
            List<Location> allowed = new ArrayList<>();
            for (Location location : (Location[]) value) {
                if (mockOnly(location) != null) allowed.add(location);
            }
            return allowed.toArray(new Location[0]);
        }
        return value;
    }

    private void hideWifiScans() {
        module.intercept(WifiManager.class, chain -> false, "startScan");
        module.intercept(WifiManager.class, chain -> Collections.emptyList(),
                "getScanResults", "getConfiguredNetworks", "getPrivilegedConfiguredNetworks");
        if (Build.VERSION.SDK_INT >= 31) {
            module.hook(WifiManager.class, (chain, value) -> redactWifiInfo(value), "getConnectionInfo");
            module.hook(NetworkCapabilities.class, (chain, value) -> redactWifiInfo(value), "getTransportInfo");
        }
    }

    private static Object redactWifiInfo(Object value) {
        if (Build.VERSION.SDK_INT < 31 || !(value instanceof WifiInfo)) return value;
        WifiInfo info = (WifiInfo) value;
        return info.makeCopy(info.getApplicableRedactions());
    }

    private void hideCells() {
        module.intercept(TelephonyManager.class, chain -> Collections.emptyList(),
                "getAllCellInfo", "getNeighboringCellInfo");
        module.intercept(TelephonyManager.class, chain -> null, "getCellLocation", "getCellIdentity");
        module.intercept(PrivacyModule.frameworkClass("android.telephony.NetworkRegistrationInfo"),
                chain -> null, "getCellIdentity");
        for (String listener : new String[]{"PhoneStateListener", "TelephonyCallback"}) {
            Class<?> stub = PrivacyModule.frameworkClass("android.telephony." + listener + "$IPhoneStateListenerStub");
            module.intercept(stub, chain -> chain.proceed(new Object[]{Collections.emptyList()}), "onCellInfoChanged");
            module.intercept(stub, chain -> null, "onCellLocationChanged");
        }
        if (Build.VERSION.SDK_INT >= 29) {
            module.intercept(TelephonyManager.class, AppLocationPrivacy::hideCellUpdate, "requestCellInfoUpdate");
        }
    }

    private static Object hideCellUpdate(Chain chain) throws Throwable {
        Object[] args = chain.getArgs().toArray();
        int last = args.length - 1;
        if (!(args[last] instanceof TelephonyManager.CellInfoCallback)) return chain.proceed();
        TelephonyManager.CellInfoCallback callback = (TelephonyManager.CellInfoCallback) args[last];
        args[last] = new TelephonyManager.CellInfoCallback() {
            @Override public void onCellInfo(List<CellInfo> ignored) {
                callback.onCellInfo(Collections.emptyList());
            }

            @Override public void onError(int errorCode, Throwable detail) {
                callback.onError(errorCode, detail);
            }
        };
        return chain.proceed(args);
    }
}
