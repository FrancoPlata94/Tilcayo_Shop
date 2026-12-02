package com.umsa.tilcayoshop.ui.pedidos;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

import com.umsa.tilcayoshop.MainActivity;
import com.umsa.tilcayoshop.R;
import com.umsa.tilcayoshop.core.session.SessionManager;
import com.umsa.tilcayoshop.core.ui.GlassSheetHelper;
import com.umsa.tilcayoshop.core.ui.SpringMotionHelper;
import com.umsa.tilcayoshop.core.util.ApiCallback;
import com.umsa.tilcayoshop.data.model.Usuario;
import com.umsa.tilcayoshop.data.repository.AuthRepository;
import com.umsa.tilcayoshop.databinding.SheetResumenVendedorBinding;

/** Resumen para el vendedor cuando cierra una subasta adjudicada. */
public class ResumenVendedorBottomSheet extends BottomSheetDialogFragment {

    private SheetResumenVendedorBinding binding;
    private String pedidoId = "";
    private String idGanador = "";
    private String nombreGanador = "";
    private double monto = 0;
    private String telefonoGanador = "";

    public static ResumenVendedorBottomSheet newInstance(String pedidoId, String idGanador,
                                                         String nombreGanador, double monto) {
        ResumenVendedorBottomSheet sheet = new ResumenVendedorBottomSheet();
        Bundle args = new Bundle();
        args.putString("pedidoId", pedidoId == null ? "" : pedidoId);
        args.putString("idGanador", idGanador == null ? "" : idGanador);
        args.putString("nombreGanador", nombreGanador == null ? "" : nombreGanador);
        args.putDouble("monto", monto);
        sheet.setArguments(args);
        return sheet;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Bundle a = getArguments();
        if (a == null) return;
        pedidoId = a.getString("pedidoId", "");
        idGanador = a.getString("idGanador", "");
        nombreGanador = a.getString("nombreGanador", "");
        monto = a.getDouble("monto", 0);
    }

    @Nullable
    @Override
    public View onCreateView(LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = SheetResumenVendedorBinding.inflate(inflater, container, false);
        binding.resumenGanador.setText("Ganador: " + (nombreGanador.isEmpty()
                ? "sin datos" : nombreGanador));
        binding.resumenMonto.setText("Monto adjudicado: Bs " + (long) monto);

        binding.resumenPedidoBtn.setOnClickListener(v -> {
            dismiss();
            if (requireActivity() instanceof MainActivity) {
                ((MainActivity) requireActivity()).irAPedidosVentas();
            }
        });
        binding.resumenChatBtn.setOnClickListener(v -> ChatPedidoBottomSheet
                .newInstance(pedidoId, idGanador, nombreGanador)
                .show(getChildFragmentManager(), "chatpedido"));
        binding.resumenWhatsappBtn.setOnClickListener(v -> abrirWhatsapp());
        binding.resumenCerrarBtn.setOnClickListener(v -> dismiss());
        SpringMotionHelper.attachPressSpring(
                binding.resumenPedidoBtn, binding.resumenChatBtn,
                binding.resumenWhatsappBtn, binding.resumenCerrarBtn);

        if (!idGanador.isEmpty()) {
            new AuthRepository(requireContext()).obtenerPerfil(idGanador,
                    new ApiCallback<Usuario>() {
                        @Override
                        public void onSuccess(Usuario u) {
                            if (u != null) telefonoGanador = u.telefonoWhatsapp;
                        }

                        @Override
                        public void onError(String error) {
                        }
                    });
        }
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        GlassSheetHelper.apply(this, view);
    }

    private void abrirWhatsapp() {
        if (telefonoGanador.isEmpty()) {
            Toast.makeText(requireContext(), "El ganador no registró WhatsApp",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        String texto = "Hola " + nombreGanador + ", felicidades por ganar en Tilcayo Shop "
                + "por Bs " + (long) monto + ". Coordinemos el pago y la entrega.";
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(
                    "https://wa.me/" + telefonoGanador + "?text=" + Uri.encode(texto))));
        } catch (Exception e) {
            Toast.makeText(requireContext(), "No se pudo abrir WhatsApp", Toast.LENGTH_SHORT).show();
        }
    }
}
