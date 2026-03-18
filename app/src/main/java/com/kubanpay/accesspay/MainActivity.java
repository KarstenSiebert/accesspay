package com.kubanpay.accesspay;

import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;

import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;

import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import androidx.preference.PreferenceManager;

import com.kubanpay.accesspay.databinding.ActivityMainBinding;
import com.kubanpay.accesspay.ui.dashboard.DashboardFragment;
import com.kubanpay.accesspay.ui.scanner.ScannerFragment;

import java.util.concurrent.Executor;

public class MainActivity extends AppCompatActivity {

    private static final String ARG_IDENTITY = "identity";
    private static final String ARG_PASSWORD = "password";
    private final static int CAMERA_ACCESS = 10;

    String[] permissions = {
            "android.permission.CAMERA"
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ActivityMainBinding binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        authenticateUser();
    }

    // Optional: menu settings
    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.action_bar_menu, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == R.id.action_settings) {
            startActivity(new Intent(this, SettingsActivity.class));
            overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    // Keep handleQrText() if other classes need to call it
    public void handleQrText(String qrText) {
        DashboardFragment dashboardFragment = DashboardFragment.newInstance(qrText);
        getSupportFragmentManager().beginTransaction()
                .setCustomAnimations(
                        R.anim.slide_in_left,
                        R.anim.slide_out_right,
                        R.anim.slide_in_right,
                        R.anim.slide_out_left
                )
                .replace(R.id.fragment_container, dashboardFragment)
                .addToBackStack(null)
                .commit();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        TokenManager tokenManager = new TokenManager(this);

        tokenManager.clearToken();
        tokenManager.clearHash();
    }

    private void authenticateUser() {
        Executor executor = ContextCompat.getMainExecutor(this);

        BiometricPrompt biometricPrompt = new BiometricPrompt(
                this,
                executor,
                new BiometricPrompt.AuthenticationCallback() {
                    @Override
                    public void onAuthenticationSucceeded(@NonNull BiometricPrompt.AuthenticationResult result) {
                        super.onAuthenticationSucceeded(result);

                        showScannerFragment();
                    }

                    @Override
                    public void onAuthenticationError(int errorCode, @NonNull CharSequence errString) {
                        super.onAuthenticationError(errorCode, errString);
                        // Toast.makeText(MainActivity.this, "Access denied", Toast.LENGTH_SHORT).show();
                        finish();
                    }
                }
        );

        BiometricPrompt.PromptInfo promptInfo = new BiometricPrompt.PromptInfo.Builder()
                .setTitle("Unlock App")
                .setSubtitle("Authenticate with your device PIN, pattern, or password")
                .setAllowedAuthenticators(BiometricManager.Authenticators.DEVICE_CREDENTIAL)
                .build();

        biometricPrompt.authenticate(promptInfo);
    }

    private void showScannerFragment() {

        SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences(this);

        if (preferences != null) {
            String identity = preferences.getString(ARG_IDENTITY, "");
            String password = preferences.getString(ARG_PASSWORD, "");

            if (identity.isEmpty() || password.isEmpty()) {
                Intent settingIntent = new Intent(this, SettingsActivity.class);
                startActivity(settingIntent);
                overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
            }
        }

        if (checkCallingOrSelfPermission(permissions[0]) == PackageManager.PERMISSION_DENIED) {
            requestPermissions(new String[]{permissions[0]}, CAMERA_ACCESS);
        }

        getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragment_container, new ScannerFragment())
                .commit();
    }

}
