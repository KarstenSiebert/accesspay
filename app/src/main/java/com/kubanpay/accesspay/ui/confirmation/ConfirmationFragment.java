package com.kubanpay.accesspay.ui.confirmation;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.util.Base64;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.kubanpay.accesspay.R;

import org.json.JSONException;
import org.json.JSONObject;

public class ConfirmationFragment extends Fragment {

    private static final String ARG_RESPONSE = "response";
    private String jsonData;
    private LinearLayout container;

    public static ConfirmationFragment newInstance(String response) {
        ConfirmationFragment fragment = new ConfirmationFragment();
        Bundle args = new Bundle();
        args.putString(ARG_RESPONSE, response);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            jsonData = getArguments().getString(ARG_RESPONSE);
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup containerView,
                             @Nullable Bundle savedInstanceState) {

        View view = inflater.inflate(R.layout.fragment_confirmation, containerView, false);
        container = view.findViewById(R.id.container);

        parseAndDisplayJson(jsonData);

        Button doneButton = view.findViewById(R.id.confirm_button);
        doneButton.setOnClickListener(v -> requireActivity().finishAffinity());

        return view;
    }

    private void addImageField(String labelText, String base64Image) {
        LayoutInflater inflater = LayoutInflater.from(getContext());
        View card = inflater.inflate(R.layout.item_field_card, container, false);

        int horizontalPadding = (int) (24 * getResources().getDisplayMetrics().density); // 24dp
        card.setPadding(horizontalPadding, card.getPaddingTop(), horizontalPadding, card.getPaddingBottom());

        TextView label = card.findViewById(R.id.label);
        label.setText(labelText);

        LinearLayout.LayoutParams tparams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        tparams.gravity = Gravity.CENTER_HORIZONTAL;
        tparams.setMargins(0, 8, 0, 8);

        label.setLayoutParams(tparams);

        if (base64Image.startsWith("data:image")) {
            base64Image = base64Image.substring(base64Image.indexOf(",") + 1);
        }
        byte[] decodedBytes = Base64.decode(base64Image, Base64.DEFAULT);
        Bitmap bitmap = BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.length);

        LinearLayout parentLayout = card.findViewById(R.id.value).getParent() instanceof LinearLayout
                ? (LinearLayout) card.findViewById(R.id.value).getParent()
                : null;

        if (parentLayout != null) {
            parentLayout.removeView(card.findViewById(R.id.value));

            ImageView imageView = new ImageView(getContext());
            imageView.setImageBitmap(bitmap);

            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            params.gravity = Gravity.CENTER_HORIZONTAL;
            params.setMargins(0, 8, 0, 8);
            imageView.setLayoutParams(params);

            parentLayout.addView(imageView);
        }

        container.addView(card);
    }

    private void parseAndDisplayJson(String jsonString) {
        try {
            JSONObject err = new JSONObject(jsonString);

            if (!err.optString("qr_code").isEmpty()) {
                addImageField("One time access code", err.optString("qr_code"));
            }
            if (!err.optString("response").isEmpty()) {
                addField("Response", err.optString("response"));
            }
            if (!err.optString("messages").isEmpty()) {
                addField("Message", err.optString("messages"));
            }

        } catch (JSONException e) {
            // e.printStackTrace();
            addField("Error", "Failed to parse JSON");
        }
    }

    private void addField(String labelText, String valueText) {
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        View card = inflater.inflate(R.layout.item_field_card, container, false);

        // Add extra padding horizontally
        int horizontalPadding = (int) (24 * getResources().getDisplayMetrics().density); // 24dp
        card.setPadding(horizontalPadding, card.getPaddingTop(), horizontalPadding, card.getPaddingBottom());

        TextView label = card.findViewById(R.id.label);
        TextView value = card.findViewById(R.id.value);

        label.setText(labelText);
        value.setText(valueText);

        container.addView(card);
    }

}
