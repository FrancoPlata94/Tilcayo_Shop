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
import androidx.core.content.ContextCompat;
import com.bumptech.glide.Glide;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

import com.umsa.tilcayoshop.R;
import com.umsa.tilcayoshop.core.ui.GlassSheetHelper;
import com.umsa.tilcayoshop.core.ui.SpringMotionHelper;
import com.umsa.tilcayoshop.databinding.SheetGanasteBinding;

/** Celebracion del ganador con pago de reserva/completo y contacto al vendedor. */
public class GanasteSubastaBottomSheet extends BottomSheetDialogFragment {

    private SheetGanasteBinding binding;
    private String pedidoId = "";
    private String qrData = "";
    private String idVendedor = "";
    private String titulo = "";
    private String imagenUrl = "";
    private double monto = 0;
    private double reserva = 0;
    private String tienda = "";
    private String ciudad = "";
    private String puntos = "";
    private String telefono = "";
    private String tipoPago = "COMPLETO";

    public static GanasteSubastaBottomSheet newInstance(String pedidoId, double monto,
                                                        String qrData, String idVendedor,
                                                        String titulo, String imagenUrl,
                                                        double reserva, String tienda,
                                                        String ciudad, String puntos,
                                                        String telefono) {
        GanasteSubastaBottomSheet sheet = new GanasteSubastaBottomSheet();
        Bundle args = new Bundle();
        args.putString("pedidoId", pedidoId == null ? "" : pedidoId);
        args.putDouble("monto", monto);
        args.putString("qrData", qrData == null ? "" : qrData);
        args.putString("idVendedor", idVendedor == null ? "" : idVendedor);
        args.putString("titulo", titulo == null ? "" : titulo);
        args.putString("imagenUrl", imagenUrl == null ? "" : imagenUrl);
        args.putDouble("reserva", reserva);
        args.putString("tienda", tienda == null ? "" : tienda);
        args.putString("ciudad", ciudad == null ? "" : ciudad);
        args.putString("puntos", puntos == null ? "" : puntos);
        args.putString("telefono", telefono == null ? "" : telefono);
        sheet.setArguments(args);
        return sheet;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Bundle a = getArguments();
        if (a == null) return;
        pedidoId = a.getString("pedidoId", "");
        monto = a.getDouble("monto", 0);
        qrData = a.getString("qrData", "");
        idVendedor = a.getString("idVendedor", "");
        titulo = a.getString("titulo", "");
        imagenUrl = a.getString("imagenUrl", "");
        reserva = a.getDouble("reserva", 0);
        tienda = a.getString("tienda", "");
        ciudad = a.getString("ciudad", "");
        puntos = a.getString("puntos", "");
        telefono = a.getString("telefono", "");
    }

    @Nullable
    @Override
    public View onCreateView(LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = SheetGanasteBinding.inflate(inflater, container, false);
        binding.ganasteTitulo.setText(titulo);
        binding.ganastePrecio.setText("Bs " + (long) monto);
        binding.ganasteVendedorTienda.setText(tienda.isEmpty() ? "Vendedor Tilcayo" : tienda);
        binding.ganasteVendedorCiudad.setText(ciudad.isEmpty() ? "" : "📍 " + ciudad);
        binding.ganasteVendedorPuntos.setText(puntos.isEmpty() ? "" : "Entregas: " + puntos);
        binding.ganasteImagen.setClipToOutline(true);
        if (!TextUtils.isEmpty(imagenUrl)) {
            Glide.with(this).load(imagenUrl).centerCrop().placeholder(R.drawable.ic_gift)
                    .into(binding.ganasteImagen);
        }

        boolean conReserva = reserva > 0 && reserva < monto;
        binding.ganasteReservaCard.setVisibility(conReserva ? View.VISIBLE : View.GONE);
        binding.ganasteReservaBtn.setVisibility(conReserva ? View.VISIBLE : View.GONE);
        binding.ganasteCompletoBtn.setVisibility(conReserva ? View.VISIBLE : View.GONE);
        if (conReserva) {
            binding.ganasteReservaCard.setText("Adelanto mínimo para reservar: Bs " + (long) reserva
                    + " · Saldo contra entrega: Bs " + (long) (monto - reserva));
        }
        actualizarMonto();

        binding.ganasteReservaBtn.setOnClickListener(v -> {
            tipoPago = "RESERVA";
            actualizarMonto();
        });
        binding.ganasteCompletoBtn.setOnClickListener(v -> {
            tipoPago = "COMPLETO";
            actualizarMonto();
        });
        binding.ganastePagarBtn.setOnClickListener(v -> PagoQrBottomSheet.newInstance(
                pedidoId, monto, reserva, qrData, idVendedor,
                "RESERVA".equals(tipoPago))
                .show(getChildFragmentManager(), "pagoqr"));
        binding.ganasteChatBtn.setOnClickListener(v -> ChatPedidoBottomSheet
                .newInstance(pedidoId, idVendedor, tienda)
                .show(getChildFragmentManager(), "chatpedido"));
        binding.ganasteWhatsappBtn.setOnClickListener(v -> abrirWhatsapp());
        SpringMotionHelper.attachPressSpring(
                binding.ganasteReservaBtn, binding.ganasteCompletoBtn,
                binding.ganastePagarBtn, binding.ganasteChatBtn, binding.ganasteWhatsappBtn);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        GlassSheetHelper.apply(this, view);
    }

    private void actualizarMonto() {
        double pago = "RESERVA".equals(tipoPago) ? reserva : monto;
        binding.ganasteMontoText.setText("Total a pagar: Bs " + (long) pago
                + " · " + ("RESERVA".equals(tipoPago) ? "Adelanto de reserva" : "Monto completo"));
        boolean esReserva = "RESERVA".equals(tipoPago);
        int active = ContextCompat.getColor(requireContext(), R.color.accent_cyan);
        int normal = ContextCompat.getColor(requireContext(), R.color.text_primary);
        binding.ganasteReservaBtn.setBackgroundResource(esReserva
                ? R.drawable.bg_chip_selected : R.drawable.bg_chip);
        binding.ganasteReservaBtn.setTextColor(esReserva ? active : normal);
        binding.ganasteCompletoBtn.setBackgroundResource(!esReserva
                ? R.drawable.bg_chip_selected : R.drawable.bg_chip);
        binding.ganasteCompletoBtn.setTextColor(!esReserva ? active : normal);
    }

    private void abrirWhatsapp() {
        if (telefono.isEmpty()) {
            Toast.makeText(requireContext(), "El vendedor no registró WhatsApp",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        String texto = "Hola " + (tienda.isEmpty() ? "" : tienda)
                + ", gané '" + titulo + "' por Bs " + (long) monto
                + " en Tilcayo Shop. Quisiera coordinar el pago y la entrega.";
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(
                    "https://wa.me/" + telefono + "?text=" +
                            Uri.encode(texto))));
        } catch (Exception e) {
            Toast.makeText(requireContext(), "No se pudo abrir WhatsApp", Toast.LENGTH_SHORT).show();
        }
    }
}
