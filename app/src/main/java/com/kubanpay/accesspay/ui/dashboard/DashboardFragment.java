package com.kubanpay.accesspay.ui.dashboard;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.preference.PreferenceManager;

import com.kubanpay.accesspay.R;
import com.kubanpay.accesspay.TokenManager;
import com.kubanpay.accesspay.ui.confirmation.ConfirmationFragment;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class DashboardFragment extends Fragment {

    private static final String ARG_JSON = "jsonData";
    private String jsonData;
    SharedPreferences preferences;
    private LinearLayout container;
    private String nonce;

    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");

    public DashboardFragment() {}

    public static DashboardFragment newInstance(String jsonData) {
        DashboardFragment fragment = new DashboardFragment();
        Bundle args = new Bundle();
        args.putString(ARG_JSON, jsonData);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (getArguments() != null) {
            jsonData = getArguments().getString(ARG_JSON);
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup containerView,
                             @Nullable Bundle savedInstanceState) {

        View view = inflater.inflate(R.layout.fragment_dashboard, containerView, false);

        container = view.findViewById(R.id.container);

        Button confirmButton = view.findViewById(R.id.confirm_button);

        preferences = PreferenceManager.getDefaultSharedPreferences(requireContext());

        parseAndDisplayJson(jsonData);

        boolean autoModeEnabled = PreferenceManager
                .getDefaultSharedPreferences(requireContext())
                .getBoolean("auto_mode", false);

        if (autoModeEnabled) {
            confirmButton.setVisibility(View.GONE);
            view.postDelayed(this::sendConfirmation, 2000);

        } else {
            confirmButton.setVisibility(View.VISIBLE);
            confirmButton.setOnClickListener(v -> sendConfirmation());
        }


        return view;
    }

    private void sendConfirmation() {
        try {
            TokenManager tokenManager = new TokenManager(requireContext());

            String token = tokenManager.getToken();

            JSONObject payload = new JSONObject();

            payload.put("nonce", nonce);

            OkHttpClient client = new OkHttpClient();
            RequestBody body = RequestBody.create(payload.toString(), JSON);

            Request request = new Request.Builder()
                    .url("https://head.wexpay.net/api/service/settle")
                    .addHeader("Authorization", "Bearer " + token)
                    .post(body)
                    .build();

            client.newCall(request).enqueue(new Callback() {
                @Override
                public void onFailure(@NonNull Call call, @NonNull IOException e) {
                    // e.printStackTrace();
                }

                @Override
                public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                    if (response.isSuccessful() || response.code() == 401 || response.code() == 404) {
                        String xhdr = response.header("X-Payment-Response");

                        if (xhdr != null && xhdr.contains("confirmed;tx=")) {

                            String responseString = response.body().string();

                            requireActivity().runOnUiThread(() -> {
                                ConfirmationFragment confirmationFragment =
                                        ConfirmationFragment.newInstance(responseString);

                                requireActivity().getSupportFragmentManager().beginTransaction()
                                        .setCustomAnimations(
                                                R.anim.slide_in_left,
                                                R.anim.slide_out_right,
                                                R.anim.slide_in_right,
                                                R.anim.slide_out_left
                                        )
                                        .replace(R.id.fragment_container, confirmationFragment)
                                        .addToBackStack(null)
                                        .commit();
                            });

                        } else {
                            requireActivity().runOnUiThread(() ->
                                    Toast.makeText(requireActivity(), "Error: X-Payment-Response" + response.code(), Toast.LENGTH_SHORT).show()
                            );
                        }
                    }

                    response.body().close();
                }
            });

        } catch (JSONException e) {
            // e.printStackTrace();
        }
    }

    private void parseAndDisplayJson(String jsonString) {
        try {
            JSONObject service = new JSONObject(jsonString);

            if (!service.optString("nonce").isEmpty()) {
                nonce = service.optString("nonce");
            }
            if (!service.optString("token").isEmpty()) {
                String token = service.optString("token");

                TokenManager tokenManager = new TokenManager(requireContext());

                tokenManager.saveToken(token);
            }
            if (!service.optString("amount").isEmpty()) {
                addField("Amount", service.optString("amount"));
            }
            if (!service.optString("currency").isEmpty()) {
                addField("Currency", service.optString("currency"));
            }
            if (!service.optString("expires").isEmpty()) {
                addField("Expires", service.optString("expires"));
            }
            if (!service.optString("receiver").isEmpty()) {
                addField("Receiver", service.optString("receiver"));
            }
            if (!service.optString("description").isEmpty()) {
                addField("Description", service.optString("description"));
            }

            } catch (JSONException e) {
            // e.printStackTrace();
            addField("Error", "Failed to parse JSON");
        }
    }

    private void addField(String labelText, String valueText) {
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        View card = inflater.inflate(R.layout.item_field_card, container, false);

        int horizontalPadding = (int) (24 * getResources().getDisplayMetrics().density); // 24dp
        card.setPadding(horizontalPadding, card.getPaddingTop(), horizontalPadding, card.getPaddingBottom());

        TextView label = card.findViewById(R.id.label);
        TextView value = card.findViewById(R.id.value);

        label.setText(labelText);
        value.setText(valueText);

        container.addView(card);
    }

}
