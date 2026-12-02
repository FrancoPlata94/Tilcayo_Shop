package com.umsa.tilcayoshop.ui.vendedor;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.FragmentManager;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

import com.umsa.tilcayoshop.R;
import com.umsa.tilcayoshop.core.session.SessionManager;
import com.umsa.tilcayoshop.core.ui.GlassSheetHelper;
import com.umsa.tilcayoshop.core.ui.SpringMotionHelper;
import com.umsa.tilcayoshop.core.util.ApiCallback;
import com.umsa.tilcayoshop.data.model.Usuario;
import com.umsa.tilcayoshop.data.repository.AuthRepository;
import com.umsa.tilcayoshop.databinding.DialogFichaVendedorBinding;

/** Ficha comercial obligatoria antes de vender, publicar o crear un Live. */
public class FichaVendedorDialog extends BottomSheetDialogFragment {

    private DialogFichaVendedorBinding binding;
    private SessionManager session;
    private AuthRepository repositorio;
    private Runnable accion;

    /** Si la ficha esta completa ejecuta la accion; si no, muestra este dialogo. */
    public static boolean verificar(android.content.Context context, SessionManager session,
                                    FragmentManager fm, Runnable accion) {
        if (session.fichaComercialCompleta()) {
            accion.run();
            return true;
        }
        FichaVendedorDialog dialog = new FichaVendedorDialog();
        dialog.setAccion(accion);
        dialog.show(fm, "fichaVendedor");
        return false;
    }

    public void setAccion(Runnable accion) {
        this.accion = accion;
    }

    @Nullable
    @Override
    public View onCreateView(LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = DialogFichaVendedorBinding.inflate(inflater, container, false);
        session = new SessionManager(requireContext());
        repositorio = new AuthRepository(requireContext());

        binding.fichaTiendaInput.setText(session.getNombreTienda());
        binding.fichaWhatsappInput.setText(session.getTelefonoWhatsapp());
        String ciudad = session.getCiudad();
        if (!TextUtils.isEmpty(ciudad)) {
            for (int i = 0; i < binding.fichaCiudadSpinner.getCount(); i++) {
                if (ciudad.equals(binding.fichaCiudadSpinner.getItemAtPosition(i))) {
                    binding.fichaCiudadSpinner.setSelection(i);
                    break;
                }
            }
        }
        binding.fichaUbicacionInput.setText(session.getUbicacionTienda());
        binding.fichaPuntosInput.setText(session.getPuntosEntrega());

        binding.fichaGuardarBtn.setOnClickListener(v -> guardar());
        binding.fichaCancelarBtn.setOnClickListener(v -> dismiss());
        SpringMotionHelper.attachPressSpring(binding.fichaGuardarBtn, binding.fichaCancelarBtn);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        GlassSheetHelper.apply(this, view);
    }

    private void guardar() {
        String tienda = binding.fichaTiendaInput.getText().toString().trim();
        String whatsapp = binding.fichaWhatsappInput.getText().toString().trim()
                .replace(" ", "").replace("+", "");
        String ciudad = binding.fichaCiudadSpinner.getSelectedItem().toString();
        String ubicacion = binding.fichaUbicacionInput.getText().toString().trim();
        String puntos = binding.fichaPuntosInput.getText().toString().trim();

        if (TextUtils.isEmpty(tienda)) {
            binding.fichaTiendaInput.setError("Ingresa el nombre de tu tienda");
            return;
        }
        if (TextUtils.isEmpty(whatsapp) || whatsapp.length() < 8) {
            binding.fichaWhatsappInput.setError("Ingresa un WhatsApp válido con código de país");
            return;
        }
        if (TextUtils.isEmpty(puntos)) {
            binding.fichaPuntosInput.setError("Indica tus puntos de entrega");
            return;
        }

        binding.fichaGuardarBtn.setEnabled(false);
        repositorio.actualizarFichaComercial(session.getIdUsuario(), tienda, whatsapp, ciudad,
                ubicacion, puntos, new ApiCallback<Usuario>() {
                    @Override
                    public void onSuccess(Usuario usuario) {
                        if (!isAdded()) return;
                        session.actualizarFichaComercial(tienda, whatsapp, ciudad, ubicacion, puntos);
                        dismiss();
                        if (accion != null) accion.run();
                        Toast.makeText(requireContext(), "Ficha comercial guardada",
                                Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onError(String error) {
                        if (!isAdded()) return;
                        binding.fichaGuardarBtn.setEnabled(true);
                        Toast.makeText(requireContext(), error, Toast.LENGTH_SHORT).show();
                    }
                });
    }
}
