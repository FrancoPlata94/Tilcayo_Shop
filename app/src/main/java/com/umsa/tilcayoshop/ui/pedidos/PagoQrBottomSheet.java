package com.umsa.tilcayoshop.ui.pedidos;

import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

import com.bumptech.glide.Glide;
import com.google.zxing.BarcodeFormat;
import com.journeyapps.barcodescanner.BarcodeEncoder;
import com.umsa.tilcayoshop.R;
import com.umsa.tilcayoshop.core.ui.GlassSheetHelper;
import com.umsa.tilcayoshop.core.ui.SpringMotionHelper;
import com.umsa.tilcayoshop.core.util.ApiCallback;
import com.umsa.tilcayoshop.core.util.FechaUtil;
import com.umsa.tilcayoshop.data.model.Pedido;
import com.umsa.tilcayoshop.data.model.Usuario;
import com.umsa.tilcayoshop.data.repository.AuthRepository;
import com.umsa.tilcayoshop.data.repository.PedidoRepository;
import com.umsa.tilcayoshop.databinding.SheetPagoQrBinding;

/** Pago QR con distinción clara entre dinero (Bs) y tiempo límite. */
public class PagoQrBottomSheet extends BottomSheetDialogFragment {

    private SheetPagoQrBinding binding;
    private PedidoRepository repositorio;
    private String pedidoId = "";
    private double monto = 0;
    private double montoReserva = 0;
    private String qrData = "";
    private String idVendedor = "";
    private long expira;
    private boolean modoReserva = false;
    private Uri comprobanteUri;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final ActivityResultLauncher<String> selector =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri == null || binding == null) return;
                comprobanteUri = uri;
                Glide.with(this).load(uri).fitCenter()
                        .placeholder(R.drawable.ic_camera).into(binding.pagoVistaComprobante);
                binding.pagoEnviarBtn.setEnabled(true);
                Toast.makeText(requireContext(), "Comprobante seleccionado", Toast.LENGTH_SHORT).show();
            });

    private final Runnable contador = new Runnable() {
        @Override
        public void run() {
            if (!isAdded() || binding == null) return;
            binding.pagoContador.setText("⏳ Tiempo límite para pagar: "
                    + FechaUtil.contador(expira - System.currentTimeMillis())
                    + " (si expira, el artículo vuelve a estar disponible)");
            handler.postDelayed(this, 1000);
        }
    };

    public static PagoQrBottomSheet newInstance(String pedidoId, double monto, String qrData) {
        return newInstance(pedidoId, monto, 0, qrData, "");
    }

    public static PagoQrBottomSheet newInstance(String pedidoId, double monto, String qrData,
                                                String idVendedor) {
        return newInstance(pedidoId, monto, 0, qrData, idVendedor);
    }

    public static PagoQrBottomSheet newInstance(String pedidoId, double monto,
                                                double montoReserva, String qrData,
                                                String idVendedor) {
        PagoQrBottomSheet sheet = new PagoQrBottomSheet();
        Bundle args = new Bundle();
        args.putString("pedidoId", pedidoId == null ? "" : pedidoId);
        args.putDouble("monto", monto);
        args.putDouble("montoReserva", montoReserva);
        args.putString("qrData", qrData == null ? "" : qrData);
        args.putString("idVendedor", idVendedor == null ? "" : idVendedor);
        args.putBoolean("usarReserva", false);
        sheet.setArguments(args);
        return sheet;
    }

    public static PagoQrBottomSheet newInstance(String pedidoId, double monto,
                                                double montoReserva, String qrData,
                                                String idVendedor, boolean usarReserva) {
        PagoQrBottomSheet sheet = newInstance(pedidoId, monto, montoReserva, qrData, idVendedor);
        if (sheet.getArguments() != null) {
            sheet.getArguments().putBoolean("usarReserva", usarReserva);
        }
        return sheet;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Bundle args = getArguments();
        if (args != null) {
            pedidoId = args.getString("pedidoId", "");
            monto = args.getDouble("monto", 0);
            montoReserva = args.getDouble("montoReserva", 0);
            qrData = args.getString("qrData", "");
            idVendedor = args.getString("idVendedor", "");
            modoReserva = args.getBoolean("usarReserva", false);
        }
        if (montoReserva < 0) montoReserva = 0;
        if (montoReserva > monto) montoReserva = monto;
        repositorio = new PedidoRepository(requireContext());
        expira = System.currentTimeMillis() + 15L * 60L * 1000L;
    }

    @Nullable
    @Override
    public View onCreateView(LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = SheetPagoQrBinding.inflate(inflater, container, false);
        binding.pagoMonto.setText("Total: Bs " + (long) monto);
        if (qrData.isEmpty()) {
            qrData = "TILCAYO|VENTA:" + pedidoId + "|MONTO:Bs" + (long) monto + "|COMPRADOR:APP";
        }
        binding.pagoCodigo.setText(qrData);
        generarQr(qrData);
        cargarQrDelVendedor();

        boolean conReserva = montoReserva > 0 && montoReserva < monto;
        binding.pagoOpcionesPago.setVisibility(conReserva ? View.VISIBLE : View.GONE);
        if (conReserva) {
            binding.pagoAdelantoBtn.setOnClickListener(v -> {
                modoReserva = true;
                actualizarPago();
            });
            binding.pagoTotalBtn.setOnClickListener(v -> {
                modoReserva = false;
                actualizarPago();
            });
        }
        actualizarPago();

        binding.pagoVistaComprobante.setClipToOutline(true);
        binding.pagoSeleccionarBtn.setOnClickListener(v -> selector.launch("image/*"));
        binding.pagoEnviarBtn.setEnabled(false);
        binding.pagoEnviarBtn.setOnClickListener(v -> {
            if (comprobanteUri == null) {
                Toast.makeText(requireContext(), "Primero selecciona el comprobante",
                        Toast.LENGTH_SHORT).show();
                return;
            }
            subirComprobante(comprobanteUri);
        });
        SpringMotionHelper.attachPressSpring(
                binding.pagoAdelantoBtn, binding.pagoTotalBtn,
                binding.pagoSeleccionarBtn, binding.pagoEnviarBtn);
        handler.post(contador);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        GlassSheetHelper.apply(this, view);
    }

    private double montoAValidar() {
        return modoReserva && montoReserva > 0 ? montoReserva : monto;
    }

    private void actualizarPago() {
        if (binding == null) return;
        if (montoReserva > 0 && montoReserva < monto) {
            binding.pagoReservaPill.setText(modoReserva
                    ? "💰 Adelanto mínimo para reservar: Bs " + (long) montoReserva
                    + " · Pagas ahora Bs " + (long) montoReserva
                    : "💰 Adelanto mínimo para reservar: Bs " + (long) montoReserva
                    + " · Pagas el total Bs " + (long) monto);
            int active = ContextCompat.getColor(requireContext(), R.color.accent_cyan);
            int normal = ContextCompat.getColor(requireContext(), R.color.text_primary);
            binding.pagoAdelantoBtn.setBackgroundResource(modoReserva
                    ? R.drawable.bg_chip_selected : R.drawable.bg_chip);
            binding.pagoAdelantoBtn.setTextColor(modoReserva ? active : normal);
            binding.pagoTotalBtn.setBackgroundResource(modoReserva
                    ? R.drawable.bg_chip : R.drawable.bg_chip_selected);
            binding.pagoTotalBtn.setTextColor(modoReserva ? normal : active);
        } else {
            binding.pagoReservaPill.setText("💰 Pago único completo: Bs " + (long) monto);
        }
        if (binding.pagoQrImage != null) generarQr(contenedorQr());
    }

    private String contenedorQr() {
        return "TILCAYO|VENTA:" + pedidoId + "|MONTO:Bs" + (long) montoAValidar()
                + "|TIPO:" + (modoReserva ? "RESERVA" : "COMPLETO") + "|COMPRADOR:APP";
    }

    /** Si el vendedor subió su QR bancario, se muestra en lugar del QR generado. */
    private void cargarQrDelVendedor() {
        if (idVendedor.isEmpty() || !isAdded()) return;
        new AuthRepository(requireContext()).obtenerPerfil(idVendedor,
                new ApiCallback<Usuario>() {
                    @Override
                    public void onSuccess(Usuario usuario) {
                        if (!isAdded() || binding == null || usuario == null
                                || usuario.qrCobroUrl == null
                                || usuario.qrCobroUrl.isEmpty()) return;
                        Glide.with(PagoQrBottomSheet.this).load(usuario.qrCobroUrl)
                                .fitCenter().placeholder(R.drawable.ic_camera)
                                .into(binding.pagoQrImage);
                        binding.pagoCodigo.setText("QR de cobro del vendedor");
                    }

                    @Override
                    public void onError(String error) {
                        // Se conserva el QR generado por ZXing.
                    }
                });
    }

    private void generarQr(String contenido) {
        try {
            BarcodeEncoder encoder = new BarcodeEncoder();
            Bitmap bitmap = encoder.encodeBitmap(contenido, BarcodeFormat.QR_CODE, 480, 480);
            binding.pagoQrImage.setImageBitmap(bitmap);
        } catch (Exception e) {
            binding.pagoQrImage.setImageResource(R.drawable.ic_gift);
        }
    }

    private void subirComprobante(Uri uri) {
        binding.pagoLoading.setVisibility(View.VISIBLE);
        binding.pagoEnviarBtn.setEnabled(false);
        Pedido pedido = new Pedido();
        pedido.id = pedidoId;
        repositorio.subirComprobante(uri, pedido, new ApiCallback<Pedido>() {
            @Override
            public void onSuccess(Pedido resultado) {
                if (!isAdded() || binding == null) return;
                binding.pagoLoading.setVisibility(View.GONE);
                Toast.makeText(requireContext(),
                        "Comprobante enviado. Esperando confirmación del vendedor.",
                        Toast.LENGTH_SHORT).show();
                dismiss();
            }

            @Override
            public void onError(String error) {
                if (!isAdded() || binding == null) return;
                binding.pagoLoading.setVisibility(View.GONE);
                binding.pagoEnviarBtn.setEnabled(true);
                Toast.makeText(requireContext(), error == null ? "Error" : error,
                        Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public void onDestroyView() {
        handler.removeCallbacks(contador);
        binding = null;
        super.onDestroyView();
    }
}
