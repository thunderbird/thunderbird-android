package org.openintents.openpgp;


import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.IntentCompat;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;

import net.thunderbird.components.core.logging.Logger;
import org.openintents.openpgp.util.OpenPgpApi;
import org.openintents.openpgp.util.OpenPgpApi.IOpenPgpCallback;
import org.openintents.openpgp.util.OpenPgpProviderUtil;
import org.openintents.openpgp.util.OpenPgpServiceConnection;
import org.openintents.openpgp.util.OpenPgpServiceConnection.OnBound;


public class OpenPgpApiManager implements DefaultLifecycleObserver {
    private static final String TAG = "OpenPgpApiManager";

    private final Context context;

    @Nullable
    private String openPgpProvider;
    @Nullable
    private OpenPgpApiManagerCallback callback;

    private OpenPgpServiceConnection openPgpServiceConnection;
    private OpenPgpApi openPgpApi;
    private PendingIntent userInteractionPendingIntent;
    private OpenPgpProviderState openPgpProviderState = OpenPgpProviderState.UNCONFIGURED;
    private final Logger logger;

    @SuppressWarnings("this-escape")
    public OpenPgpApiManager(Context context, LifecycleOwner lifecycleOwner, Logger logger) {
        this.context = context;
        this.logger = logger;

        lifecycleOwner.getLifecycle().addObserver(this);
    }

    @Override
    public void onCreate(@NonNull LifecycleOwner owner) {
        setupCryptoProvider();
    }

    @Override
    public void onStart(@NonNull LifecycleOwner owner) {
        refreshConnection();
    }

    @Override
    public void onDestroy(@NonNull LifecycleOwner owner) {
        disconnect();
    }

    public void setOpenPgpProvider(@Nullable String openPgpProvider, OpenPgpApiManagerCallback callback) {
        if (openPgpProvider == null || !openPgpProvider.equals(this.openPgpProvider)) {
            disconnect();
        }

        this.openPgpProvider = openPgpProvider;
        this.callback = callback;

        setupCryptoProvider();
    }

    private void setupCryptoProvider() {
        if (TextUtils.isEmpty(openPgpProvider)) {
            setOpenPgpProviderState(OpenPgpProviderState.UNCONFIGURED);
            return;
        }

        boolean providerIsBound = openPgpServiceConnection != null && openPgpServiceConnection.isBound();
        if (providerIsBound) {
            refreshConnection();
            return;
        }

        if (openPgpServiceConnection != null) {
            // An OpenPgpServiceConnection has already been created, but hasn't been bound yet.
            // We'll just wait for OnBound.onBound() to be called.
            return;
        }

        setOpenPgpProviderState(OpenPgpProviderState.UNINITIALIZED);
        openPgpServiceConnection = new OpenPgpServiceConnection(context, openPgpProvider, new OnBound() {
            @Override
            public void onBound(IOpenPgpService2 service) {
                openPgpApi = new OpenPgpApi(context, service, logger);
                refreshConnection();
            }

            @Override
            public void onError(Exception e) {
                logger.error(TAG, e, () -> "error connecting to crypto provider!");
                setOpenPgpProviderState(OpenPgpProviderState.ERROR);
                callbackOpenPgpProviderError(OpenPgpProviderError.ConnectionFailed);
            }
        });
        refreshConnection();
    }

    public void refreshConnection() {
        boolean isOkStateButLostConnection = openPgpProviderState == OpenPgpProviderState.OK &&
                (openPgpServiceConnection == null || !openPgpServiceConnection.isBound());
        if (isOkStateButLostConnection) {
            userInteractionPendingIntent = null;
            setOpenPgpProviderState(OpenPgpProviderState.ERROR);
            callbackOpenPgpProviderError(OpenPgpProviderError.ConnectionLost);
            return;
        }

        if (openPgpServiceConnection == null) {
            userInteractionPendingIntent = null;
            setupCryptoProvider();
            return;
        }

        if (!openPgpServiceConnection.isBound()) {
            userInteractionPendingIntent = null;
            String provider = openPgpProvider;
            OpenPgpServiceConnection serviceConnection = openPgpServiceConnection;
            logger.debug(TAG, null, () ->
                    "attempting to bind to openpgp provider: " + provider + " (" + serviceConnection + ")");
            openPgpServiceConnection.bindToService();
            return;
        }

        if (userInteractionPendingIntent != null) {
            setOpenPgpProviderState(OpenPgpProviderState.UI_REQUIRED);
            return;
        }

        Intent intent = new Intent(OpenPgpApi.ACTION_CHECK_PERMISSION);
        getOpenPgpApi().executeApiAsync(intent, null, null, new IOpenPgpCallback() {
            @Override
            public void onReturn(Intent result) {
                if (openPgpProviderState != OpenPgpProviderState.UNCONFIGURED) {
                    onPgpPermissionCheckResult(result);
                }
            }
        });
    }

    public void onUserInteractionResult() {
        userInteractionPendingIntent = null;
        refreshConnection();
    }

    public PendingIntent getUserInteractionPendingIntent() {
        return userInteractionPendingIntent;
    }

    private void onPgpPermissionCheckResult(Intent result) {
        int resultCode = result.getIntExtra(OpenPgpApi.RESULT_CODE, OpenPgpApi.RESULT_CODE_ERROR);
        switch (resultCode) {
            case OpenPgpApi.RESULT_CODE_SUCCESS:
                setOpenPgpProviderState(OpenPgpProviderState.OK);
                break;

            case OpenPgpApi.RESULT_CODE_USER_INTERACTION_REQUIRED:
                userInteractionPendingIntent = IntentCompat.getParcelableExtra(result, OpenPgpApi.RESULT_INTENT, PendingIntent.class);
                setOpenPgpProviderState(OpenPgpProviderState.UI_REQUIRED);
                break;

            case OpenPgpApi.RESULT_CODE_ERROR:
            default:
                if (result.hasExtra(OpenPgpApi.RESULT_ERROR)) {
                    OpenPgpError error = IntentCompat.getParcelableExtra(result, OpenPgpApi.RESULT_ERROR, OpenPgpError.class);
                    handleOpenPgpError(error);
                } else {
                    setOpenPgpProviderState(OpenPgpProviderState.ERROR);
                    callbackOpenPgpProviderError(OpenPgpProviderError.ConnectionFailed);
                }
                break;
        }
    }

    private void setOpenPgpProviderState(OpenPgpProviderState state) {
        boolean statusChanged = openPgpProviderState != state;
        if (statusChanged) {
            OpenPgpProviderState oldState = openPgpProviderState;
            logger.debug(TAG, null, () -> "callback provider status changed from " + oldState + " to " + state);
            openPgpProviderState = state;
            if (callback != null) {
                callback.onOpenPgpProviderStatusChanged();
            }
        }
    }

    private void handleOpenPgpError(@Nullable OpenPgpError error) {
        logger.error(TAG, null, () -> "OpenPGP Api error: " + error);

        if (error != null && error.getErrorId() == OpenPgpError.INCOMPATIBLE_API_VERSIONS) {
            callbackOpenPgpProviderError(OpenPgpProviderError.VersionIncompatible);
            setOpenPgpProviderState(OpenPgpProviderState.UNCONFIGURED);
        } else {
            callbackOpenPgpProviderError(OpenPgpProviderError.ConnectionFailed);
            setOpenPgpProviderState(OpenPgpProviderState.ERROR);
        }
    }

    private void callbackOpenPgpProviderError(OpenPgpProviderError providerError) {
        logger.debug(TAG, null, () -> "callback provider connection error " + providerError);
        if (callback != null) {
            callback.onOpenPgpProviderError(providerError);
        }
    }

    private void disconnect() {
        openPgpApi = null;
        if (openPgpServiceConnection != null) {
            openPgpServiceConnection.unbindFromService();
        }
        openPgpServiceConnection = null;
    }

    public Logger getLogger() {
        return logger;
    }

    public OpenPgpApi getOpenPgpApi() {
        if (openPgpServiceConnection == null || !openPgpServiceConnection.isBound()) {
            logger.error(TAG, null, () -> "Obtained OpenPgpApi object, but service is not bound! Inconsistent state?");
        }
        return openPgpApi;
    }

    public String getReadableOpenPgpProviderName() {
        String openPgpProviderName =
                OpenPgpProviderUtil.getOpenPgpProviderName(context.getPackageManager(), openPgpProvider);
        return openPgpProviderName != null ? openPgpProviderName : openPgpProvider;
    }

    @NonNull
    public OpenPgpProviderState getOpenPgpProviderState() {
        return openPgpProviderState;
    }

    public enum OpenPgpProviderState {
        UNCONFIGURED,
        UNINITIALIZED,
        UI_REQUIRED,
        ERROR,
        OK
    }

    public enum OpenPgpProviderError {
        ConnectionFailed, ConnectionLost, VersionIncompatible
    }

    public interface OpenPgpApiManagerCallback {
        void onOpenPgpProviderStatusChanged();
        void onOpenPgpProviderError(OpenPgpProviderError error);
    }
}
