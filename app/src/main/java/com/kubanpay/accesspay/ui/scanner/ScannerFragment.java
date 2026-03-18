package com.kubanpay.accesspay.ui.scanner;

import static com.kubanpay.accesspay.ClientFactory.JSON;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Base64;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.preference.PreferenceManager;

import com.kubanpay.accesspay.ClientFactory;
import com.kubanpay.accesspay.QRCodeScanner;
import com.kubanpay.accesspay.R;
import com.kubanpay.accesspay.TokenManager;
import com.kubanpay.accesspay.ui.confirmation.ConfirmationFragment;
import com.kubanpay.accesspay.ui.dashboard.DashboardFragment;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

public class ScannerFragment extends Fragment {

    private QRCodeScanner qrScanner;
    private static final String ARG_IDENTITY = "identity";
    private static final String ARG_PASSWORD = "password";

    private String identity = "";
    private String password = "";

    private boolean scanModeEnabled = false;
    SharedPreferences preferences;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_scanner, container, false);

        preferences = PreferenceManager.getDefaultSharedPreferences(requireContext());

        scanModeEnabled = PreferenceManager
                .getDefaultSharedPreferences(requireContext())
                .getBoolean("scan_mode", false);

        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        startScanner();
    }

    @Override
    public void onPause() {
        super.onPause();
        if (qrScanner != null) {
            qrScanner.stopQRCodeScanning();
        }
    }

    private void startScanner() {
        if (qrScanner == null) qrScanner = new QRCodeScanner();
        else qrScanner.stopQRCodeScanning();

        qrScanner.startQRCodeScanner(requireContext(), requireActivity(),
                requireView().findViewById(R.id.previewView),
                qrText -> requireActivity().runOnUiThread(() -> handleQrText(qrText))
        );
    }

    public static String base64DecodeUTF8(String base64) {
        byte[] decodedBytes = Base64.decode(base64, Base64.DEFAULT);
        return new String(decodedBytes, StandardCharsets.UTF_8);
    }

    private boolean isJsonObject(String text) {
        if (text == null) return false;
        text = text.trim();
        return text.startsWith("{") && text.endsWith("}");
    }

    private void handleQrText(String qrText) {

        preferences = PreferenceManager.getDefaultSharedPreferences(requireContext());

        String decodedText = base64DecodeUTF8(qrText);

        String nonce = qrText;

        String username = "";

        String usermail = "";

        if (isJsonObject(decodedText)) {

            try {
                JSONObject json = new JSONObject(decodedText);

                username = json.optString("user_name", "");

                usermail = json.optString("user_email", "");

                if (username.isEmpty() || usermail.isEmpty()) {
                    nonce = json.optString("nonce", "");

                } else {
                    nonce = json.optString("fingerprint", "");
                }

            } catch (JSONException e) {
                // JSON malformed: keep nonce null or handle it
            }

        } else {

            if (decodedText.startsWith("asset1")) {
                nonce = decodedText;
            }
        }

        if (preferences != null) {
                identity = preferences.getString(ARG_IDENTITY, "");
                password = preferences.getString(ARG_PASSWORD, "");
        }

        OkHttpClient client = ClientFactory.getClient();

        if (client != null && !nonce.isEmpty()) {
            JSONObject payload = new JSONObject();

            try {
                payload.put("email", identity);
                payload.put("password", password);

                if (nonce.startsWith("asset1")) {
                    payload.put("service", nonce);

                } else {
                    payload.put("service", nonce.substring(0, 32));
                }

                scanModeEnabled = PreferenceManager
                        .getDefaultSharedPreferences(requireContext())
                        .getBoolean("scan_mode", false);

                if (scanModeEnabled) {
                    if (!username.isEmpty()) {
                        payload.put("user_name", username);
                    }
                    if (!usermail.isEmpty()) {
                        payload.put("user_email", usermail);
                    }
                }

            } catch (JSONException e) {
                throw new RuntimeException(e);
            }

            RequestBody body = RequestBody.create(payload.toString(), JSON);

            Request request = new Request.Builder()
                    .url("https://head.wexpay.net/api/login")
                    .addHeader("Content-Type", "application/json")
                    .post(body)
                    .build();

            client.newCall(request).enqueue(new Callback() {
                @Override
                public void onFailure(@NonNull Call call, @NonNull IOException e) {
                    // e.printStackTrace();
                }

                @Override
                public void onResponse(@NonNull Call call, @NonNull Response response) {

                    String hash = response.header("X-Payment-Request") != null
                            ? response.header("X-Payment-Request")
                            : "";

                    if ((response.code() == 402) && !hash.isEmpty()) {

                        TokenManager tokenManager = new TokenManager(requireContext());

                        tokenManager.saveHash(hash);

                        try (ResponseBody responseBody = response.body()) {
                            JSONObject responseJson = new JSONObject(responseBody.string());

                            String qrReturn = responseJson.toString();

                            requireActivity().runOnUiThread(() -> {

                                qrScanner.stopQRCodeScanning();

                                DashboardFragment dashboardFragment = DashboardFragment.newInstance(qrReturn);

                                requireActivity().getSupportFragmentManager().beginTransaction().setCustomAnimations(
                                                    R.anim.slide_in_left,
                                                    R.anim.slide_out_right,
                                                    R.anim.slide_in_right,
                                                    R.anim.slide_out_left
                                            )
                                            .replace(R.id.fragment_container, dashboardFragment)
                                            .addToBackStack(null)
                                            .commit();
                            });

                        } catch (IOException | JSONException e) {
                            throw new RuntimeException(e);
                        }

                    } else {
                        if (response.code() == 404 || response.code() == 401) {
                            try (ResponseBody responseBody = response.body()) {
                                JSONObject responseJson = new JSONObject(responseBody.string());
                                String errorMessage = responseJson.getString("status");

                                if (!errorMessage.isEmpty()) {
                                    requireActivity().runOnUiThread(() ->
                                            Toast.makeText(requireActivity(), errorMessage, Toast.LENGTH_SHORT).show());
                                }

                            } catch (IOException | JSONException e) {
                                throw new RuntimeException(e);
                            }

                        } else {
                            try (ResponseBody responseBody = response.body()) {

                                String qrReturn = responseBody.string();

                                requireActivity().runOnUiThread(() -> {

                                    qrScanner.stopQRCodeScanning();

                                    ConfirmationFragment confirmationFragment = ConfirmationFragment.newInstance(qrReturn);

                                    requireActivity().getSupportFragmentManager().beginTransaction().setCustomAnimations(
                                                        R.anim.slide_in_left,
                                                        R.anim.slide_out_right,
                                                        R.anim.slide_in_right,
                                                        R.anim.slide_out_left
                                                )
                                                .replace(R.id.fragment_container, confirmationFragment)
                                                .addToBackStack(null)
                                                .commit();
                                });

                            } catch (IOException e) {
                                // throw new RuntimeException(e);
                            }
                        }
                    }

                    response.body().close();
                }
            });
        }
    }
}
