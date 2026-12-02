package com.umsa.tilcayoshop.ui.pedidos;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.bumptech.glide.Glide;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

import com.umsa.tilcayoshop.R;
import com.umsa.tilcayoshop.core.ui.GlassSheetHelper;
import com.umsa.tilcayoshop.core.ui.SpringMotionHelper;
import com.umsa.tilcayoshop.core.util.ApiCallback;
import com.umsa.tilcayoshop.data.model.Usuario;
import com.umsa.tilcayoshop.data.repository.AuthRepository;
import com.umsa.tilcayoshop.databinding.DialogPerfilUsuarioBinding;

/** Perfil público del comprador, mostrado desde Mis Ventas. */
public class PerfilUsuarioDialog extends BottomSheetDialogFragment {

    private DialogPerfilUsuarioBinding binding;
    private String idUsuario = "";
    private Usuario usuario;

    public static PerfilUsuarioDialog newInstance(String idUsuario) {
        PerfilUsuarioDialog dialog = new PerfilUsuarioDialog();
        Bundle args = new Bundle();
        args.putString("idUsuario", idUsuario == null ? "" : idUsuario);
        dialog.setArguments(args);
        return dialog;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Bundle args = getArguments();
        if (args != null) idUsuario = args.getString("idUsuario", "");
    }

    @Nullable
    @Override
    public View onCreateView(LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = DialogPerfilUsuarioBinding.inflate(inflater, container, false);
        binding.perfilUsuarioCerrarBtn.setOnClickListener(v -> dismiss());
        binding.perfilUsuarioWhatsappBtn.setOnClickListener(v -> abrirWhatsapp());
        SpringMotionHelper.attachPressSpring(
                binding.perfilUsuarioWhatsappBtn, binding.perfilUsuarioCerrarBtn);
        cargar();
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        GlassSheetHelper.apply(this, view);
    }

    private void cargar() {
        if (idUsuario.isEmpty()) return;
        new AuthRepository(requireContext()).obtenerPerfil(idUsuario, new ApiCallback<Usuario>() {
            @Override
            public void onSuccess(Usuario u) {
                if (binding == null || !isAdded() || u == null) return;
                usuario = u;
                binding.perfilUsuarioNombre.setText(TextUtils.isEmpty(u.nombre)
                        ? "Comprador" : u.nombre);
                binding.perfilUsuarioTiktok.setText(TextUtils.isEmpty(u.tiktokUsername)
                        ? "@sin_tiktok" : "@" + u.tiktokUsername);
                binding.perfilUsuarioCiudad.setText(TextUtils.isEmpty(u.ciudad)
                        ? "Ciudad no registrada" : "📍 " + u.ciudad + " · " + u.ubicacionTienda);
                if (!TextUtils.isEmpty(u.fotoUrl)) {
                    Glide.with(PerfilUsuarioDialog.this).load(u.fotoUrl).circleCrop()
                            .placeholder(R.drawable.ic_logo_tilcayo)
                            .into(binding.perfilUsuarioAvatar);
                }
            }

            @Override
            public void onError(String error) {
                if (isAdded()) Toast.makeText(requireContext(), "No se pudo cargar el perfil",
                        Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void abrirWhatsapp() {
        if (usuario == null || TextUtils.isEmpty(usuario.telefonoWhatsapp)) {
            Toast.makeText(requireContext(), "El comprador no registró WhatsApp",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            String texto = "Hola " + (TextUtils.isEmpty(usuario.nombre) ? "" : usuario.nombre)
                    + ", saludos desde Tilcayo Shop. Quisiera coordinar tu pedido.";
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(
                    "https://wa.me/" + usuario.telefonoWhatsapp + "?text=" + Uri.encode(texto))));
        } catch (Exception e) {
            Toast.makeText(requireContext(), "No se pudo abrir WhatsApp", Toast.LENGTH_SHORT).show();
        }
    }
}
