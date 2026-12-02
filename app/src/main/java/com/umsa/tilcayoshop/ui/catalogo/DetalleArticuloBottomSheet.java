package com.umsa.tilcayoshop.ui.catalogo;

import android.content.Intent;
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
import com.umsa.tilcayoshop.core.session.SessionManager;
import com.umsa.tilcayoshop.core.ui.GlassDialogHelper;
import com.umsa.tilcayoshop.core.ui.GlassSheetHelper;
import com.umsa.tilcayoshop.core.ui.SpringMotionHelper;
import com.umsa.tilcayoshop.core.util.ApiCallback;
import com.umsa.tilcayoshop.data.model.Articulo;
import com.umsa.tilcayoshop.data.model.Pedido;
import com.umsa.tilcayoshop.data.model.SalaTransmision;
import com.umsa.tilcayoshop.data.model.Usuario;
import com.umsa.tilcayoshop.data.repository.AuthRepository;
import com.umsa.tilcayoshop.data.repository.PedidoRepository;
import com.umsa.tilcayoshop.data.repository.SalaSubastaRepository;
import com.umsa.tilcayoshop.databinding.SheetDetalleArticuloBinding;
import com.umsa.tilcayoshop.ui.live.SalaEnVivoActivity;
import com.umsa.tilcayoshop.ui.pedidos.PagoQrBottomSheet;

/** Detalle del articulo con la ficha comercial del vendedor. */
public class DetalleArticuloBottomSheet extends BottomSheetDialogFragment {

    private SheetDetalleArticuloBinding binding;
    private Articulo articulo;
    private SessionManager session;

    public static DetalleArticuloBottomSheet newInstance(Articulo articulo) {
        DetalleArticuloBottomSheet sheet = new DetalleArticuloBottomSheet();
        sheet.articulo = articulo;
        return sheet;
    }

    @Nullable
    @Override
    public View onCreateView(LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = SheetDetalleArticuloBinding.inflate(inflater, container, false);
        session = new SessionManager(requireContext());
        if (articulo == null) {
            dismiss();
            return binding.getRoot();
        }

        binding.detalleTitulo.setText(articulo.titulo);
        binding.detallePrecio.setText("Bs " + (long) articulo.precioBase);
        binding.detalleReserva.setText(articulo.montoReserva > 0
                ? "Adelanto mínimo para reservar: Bs " + (long) articulo.montoReserva
                : "Pago completo · Sin adelanto");
        binding.detalleDescripcion.setText(TextUtils.isEmpty(articulo.descripcion)
                ? "Sin descripción" : articulo.descripcion);
        boolean bloqueado = articulo.estaBloqueado();
        binding.detalleBadge.setText(bloqueado ? "BLOQUEADO · LIVE" : "DISPONIBLE");
        binding.detalleBadge.setBackgroundResource(bloqueado
                ? R.drawable.bg_badge_magenta : R.drawable.bg_badge_cyan);
        binding.detalleComprarBtn.setVisibility(bloqueado ? View.GONE : View.VISIBLE);
        binding.detalleSalaBtn.setVisibility(bloqueado ? View.VISIBLE : View.GONE);
        binding.detalleImagen.setClipToOutline(true);
        if (!TextUtils.isEmpty(articulo.imagenUrl)) {
            Glide.with(this).load(articulo.imagenUrl).centerCrop()
                    .placeholder(R.drawable.ic_gift).into(binding.detalleImagen);
        }

        binding.detalleComprarBtn.setOnClickListener(v -> comprar());
        binding.detalleSalaBtn.setOnClickListener(v -> irASala());
        SpringMotionHelper.attachPressSpring(binding.detalleComprarBtn, binding.detalleSalaBtn);
        cargarVendedor();
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        GlassSheetHelper.apply(this, view);
    }

    private void cargarVendedor() {
        new AuthRepository(requireContext()).obtenerPerfil(articulo.idVendedor,
                new ApiCallback<Usuario>() {
                    @Override
                    public void onSuccess(Usuario u) {
                        if (!isAdded() || u == null) return;
                        binding.detalleVendedorTienda.setText(u.nombreTiendaOCorreo());
                        binding.detalleVendedorCiudad.setText(TextUtils.isEmpty(u.ciudad)
                                ? "Ciudad no registrada" : "📍 " + u.ciudad);
                        binding.detalleVendedorZona.setText(TextUtils.isEmpty(u.ubicacionTienda)
                                ? "" : "Zona: " + u.ubicacionTienda);
                        binding.detalleVendedorPuntos.setText(TextUtils.isEmpty(u.puntosEntrega)
                                ? "Entregas a coordinar" : "Entregas: " + u.puntosEntrega);
                        int estrellas = (int) Math.round(u.calificacionPromedio);
                        StringBuilder s = new StringBuilder();
                        for (int i = 0; i < 5; i++) s.append(i < estrellas ? "★" : "☆");
                        binding.detalleVendedorRating.setText(s.toString());
                        if (!TextUtils.isEmpty(u.fotoUrl)) {
                            Glide.with(DetalleArticuloBottomSheet.this).load(u.fotoUrl)
                                    .circleCrop().placeholder(R.drawable.ic_logo_tilcayo)
                                    .into(binding.detalleVendedorAvatar);
                        }
                    }

                    @Override
                    public void onError(String error) {
                        // Se muestran los datos basicos.
                    }
                });
    }

    private void comprar() {
        GlassDialogHelper.verificarAccesoRegistrado(requireContext(), session, () -> {
            String alias = session.getNombre().isEmpty() ? "Comprador" : session.getNombre();
            new PedidoRepository(requireContext()).comprarDirecto(articulo, session.getIdUsuario(),
                    alias, new ApiCallback<Pedido>() {
                        @Override
                        public void onSuccess(Pedido pedido) {
                            if (pedido == null) {
                                Toast.makeText(requireContext(), "No se pudo crear el pedido",
                                        Toast.LENGTH_SHORT).show();
                                return;
                            }
                            PagoQrBottomSheet.newInstance(pedido.id, pedido.montoFinal,
                                    pedido.codigoQrData, pedido.idVendedor)
                                    .show(getChildFragmentManager(), "pagoqr");
                        }

                        @Override
                        public void onError(String error) {
                            if (isAdded()) GlassDialogHelper.mostrarMensaje(requireContext(),
                                    "Compra", error);
                        }
                    });
        });
    }

    private void irASala() {
        new SalaSubastaRepository(requireContext()).listarSalas(
                new ApiCallback<java.util.List<SalaTransmision>>() {
                    @Override
                    public void onSuccess(java.util.List<SalaTransmision> salas) {
                        SalaTransmision elegida = null;
                        for (SalaTransmision s : salas) {
                            if (s.estaEnVivo()) {
                                elegida = s;
                                break;
                            }
                        }
                        if (elegida == null) {
                            if (isAdded()) GlassDialogHelper.mostrarMensaje(requireContext(),
                                    "Sala Live", "No hay una sala en vivo en este momento.");
                            return;
                        }
                        Intent intent = new Intent(requireContext(), SalaEnVivoActivity.class);
                        intent.putExtra("salaId", elegida.id);
                        intent.putExtra("salaTitulo", elegida.titulo);
                        intent.putExtra("tiktokUsername", elegida.tiktokUsername);
                        intent.putExtra("idVendedor", elegida.idVendedor);
                        startActivity(intent);
                    }

                    @Override
                    public void onError(String error) {
                        if (isAdded()) Toast.makeText(requireContext(), error,
                                Toast.LENGTH_SHORT).show();
                    }
                });
    }
}
