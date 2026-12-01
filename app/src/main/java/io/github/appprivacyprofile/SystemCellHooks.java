package io.github.appprivacyprofile;

import android.content.SharedPreferences;
import android.os.Binder;
import android.os.Build;
import android.os.Bundle;
import android.os.Process;
import android.os.SystemClock;
import android.telephony.CellInfo;
import android.telephony.CellInfoLte;
import android.telephony.CellIdentityLte;
import android.telephony.ServiceState;
import android.telephony.cdma.CdmaCellLocation;
import android.telephony.gsm.GsmCellLocation;
import android.util.Log;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import io.github.libxposed.api.XposedModule;

final class SystemCellHooks {
    private static final String TAG = "SystemCellProfile";
    private final XposedModule module;
    private final AtomicBoolean loggedError = new AtomicBoolean();
    private volatile SharedPreferences preferences;

    SystemCellHooks(XposedModule module) {
        this.module = module;
    }

    void installPhoneService(ClassLoader loader) {
        Class<?> phone = find("com.android.phone.PhoneInterfaceManager", loader);
        install(phone, false, "getAllCellInfo", "getCellLocation", "getCellIdentity",
                "getNeighboringCellInfo", "getServiceState", "getServiceStateForSubscriber");
        install(find("android.telephony.ICellInfoCallback$Stub$Proxy", null), true, "onCellInfo");
        install(find("com.android.internal.telephony.ICellInfoCallback$Stub$Proxy", null), true, "onCellInfo");
    }

    void installRegistryCallbacks() {
        install(find("com.android.internal.telephony.IPhoneStateListener$Stub$Proxy", null), true,
                "onCellInfoChanged", "onCellLocationChanged", "onServiceStateChanged");
    }

    private void install(Class<?> owner, boolean callback, String... names) {
        if (owner == null) return;
        try {
            List<String> methods = Arrays.asList(names);
            for (Method method : owner.getDeclaredMethods()) {
                String name = method.getName();
                if (!methods.contains(name) || (callback && method.getParameterCount() != 1)) continue;
                module.hook(method).intercept(chain -> {
                    if (callback) {
                        Object source = chain.getArg(0);
                        Object result = replace(name, source);
                        return source == result ? chain.proceed() : chain.proceed(new Object[]{result});
                    }
                    Object result = chain.proceed();
                    // Leave the phone process's own internal queries alone.
                    return Binder.getCallingPid() == Process.myPid() ? result : replace(name, result);
                });
            }
            Log.i(TAG, "基站配置入口已加载 " + owner.getName());
        } catch (RuntimeException | LinkageError e) {
            logFailure(e);
        }
    }

    private Object replace(String method, Object value) {
        // Null and empty responses include permission denials and no-service states.
        if (value == null || value instanceof List && ((List<?>) value).isEmpty()) return value;
        try {
            SharedPreferences prefs = preferences;
            if (prefs == null) {
                prefs = module.getRemotePreferences(SystemCellProfile.PREFERENCES);
                preferences = prefs;
            }
            if (!prefs.getBoolean(SystemCellProfile.LINKED, false)) return value;
            SystemCellProfile cell = SystemCellProfile.active(prefs.getAll());
            if (cell == null) return value;
            switch (method) {
                case "getAllCellInfo":
                case "onCellInfo":
                case "onCellInfoChanged":
                    return value instanceof List ? Collections.singletonList(cellInfo(cell)) : value;
                case "getNeighboringCellInfo":
                    return value instanceof List ? Collections.emptyList() : value;
                case "getCellLocation":
                case "getCellIdentity":
                case "onCellLocationChanged":
                    if (value instanceof Bundle) return replaceLegacyLocation((Bundle) value, cell);
                    return hasCellLocation(value) ? identity(cell) : value;
                case "getServiceState":
                case "getServiceStateForSubscriber":
                case "onServiceStateChanged":
                    return Build.VERSION.SDK_INT >= 29 && value instanceof ServiceState
                            ? replaceServiceState((ServiceState) value, cell) : value;
                default:
                    return value;
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            logFailure(e);
            return value;
        }
    }

    private static Object replaceLegacyLocation(Bundle source, SystemCellProfile cell) {
        if (source.getInt("cid", -1) < 0) return source;
        Bundle result = new Bundle(source);
        result.putInt("lac", cell.tac);
        result.putInt("cid", cell.ci);
        result.putInt("psc", -1);
        return result;
    }

    private static boolean hasCellLocation(Object value) throws ReflectiveOperationException {
        if (value == null) return false;
        if ("android.telephony.CellIdentityNr".equals(value.getClass().getName())) {
            long nci = (long) value.getClass().getMethod("getNci").invoke(value);
            return nci >= 0 && nci <= 0xfffffffffL;
        }
        Object location = value.getClass().getMethod("asCellLocation").invoke(value);
        if (location instanceof GsmCellLocation) return ((GsmCellLocation) location).getCid() >= 0;
        if (location instanceof CdmaCellLocation) return ((CdmaCellLocation) location).getBaseStationId() >= 0;
        return false;
    }

    private static ServiceState replaceServiceState(ServiceState source, SystemCellProfile cell)
            throws ReflectiveOperationException {
        Method registrations = ServiceState.class.getMethod("getNetworkRegistrationInfoList");
        List<?> records = (List<?>) registrations.invoke(source);
        ServiceState result = null;
        for (Object record : records) {
            Class<?> type = record.getClass();
            Field field = type.getDeclaredField("mCellIdentity");
            field.setAccessible(true);
            if (!hasCellLocation(field.get(record))) continue;
            if (result == null) result = new ServiceState(source);
            // AOSP returns copied registration records, so the live radio state is untouched.
            field.set(record, identity(cell));
            ServiceState.class.getMethod("addNetworkRegistrationInfo", type).invoke(result, record);
        }
        return result == null ? source : result;
    }

    private static CellInfoLte cellInfo(SystemCellProfile cell) throws ReflectiveOperationException {
        CellInfoLte info = CellInfoLte.class.getConstructor().newInstance();
        CellInfoLte.class.getMethod("setCellIdentity", CellIdentityLte.class).invoke(info, identity(cell));
        CellInfo.class.getMethod("setRegistered", boolean.class).invoke(info, true);
        CellInfo.class.getMethod("setTimeStamp", long.class).invoke(info, SystemClock.elapsedRealtimeNanos());
        if (Build.VERSION.SDK_INT >= 28) {
            CellInfo.class.getMethod("setCellConnectionStatus", int.class).invoke(info, CellInfo.CONNECTION_PRIMARY_SERVING);
        }
        return info;
    }

    private static CellIdentityLte identity(SystemCellProfile cell) throws ReflectiveOperationException {
        int unknown = Integer.MAX_VALUE;
        if (Build.VERSION.SDK_INT >= 30) {
            Class<?> csg = Class.forName("android.telephony.ClosedSubscriberGroupInfo");
            return CellIdentityLte.class.getConstructor(int.class, int.class, int.class, int.class,
                            int[].class, int.class, String.class, String.class, String.class, String.class,
                            Collection.class, csg)
                    .newInstance(cell.ci, cell.pci, cell.tac, cell.earfcn, new int[0], unknown,
                            cell.mcc, cell.mnc, null, null, Collections.emptyList(), null);
        }
        if (Build.VERSION.SDK_INT >= 28) {
            return CellIdentityLte.class.getConstructor(int.class, int.class, int.class, int.class, int.class,
                            String.class, String.class, String.class, String.class)
                    .newInstance(cell.ci, cell.pci, cell.tac, cell.earfcn, unknown, cell.mcc, cell.mnc, null, null);
        }
        return CellIdentityLte.class.getConstructor(int.class, int.class, int.class, int.class, int.class, int.class)
                .newInstance(Integer.parseInt(cell.mcc), Integer.parseInt(cell.mnc), cell.ci, cell.pci, cell.tac, cell.earfcn);
    }

    private static Class<?> find(String name, ClassLoader loader) {
        try {
            return Class.forName(name, false, loader);
        } catch (ClassNotFoundException | LinkageError e) {
            return null;
        }
    }

    private void logFailure(Throwable error) {
        if (loggedError.compareAndSet(false, true)) Log.w(TAG, "基站配置不可用，保留原有系统返回值。", error);
    }
}
