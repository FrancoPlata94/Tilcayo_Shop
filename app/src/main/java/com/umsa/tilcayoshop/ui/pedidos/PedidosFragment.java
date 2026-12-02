package com.umsa.tilcayoshop.ui.pedidos;

import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.bumptech.glide.Glide;
import com.google.gson.JsonObject;
import com.umsa.tilcayoshop.R;
import com.umsa.tilcayoshop.core.config.RealtimeManager;
import com.umsa.tilcayoshop.core.session.SessionManager;
import com.umsa.tilcayoshop.core.ui.GlassDialogHelper;
import com.umsa.tilcayoshop.core.util.ApiCallback;
import com.umsa.tilcayoshop.core.util.FechaUtil;
import com.umsa.tilcayoshop.data.model.Articulo;
import com.umsa.tilcayoshop.data.model.Pedido;
import com.umsa.tilcayoshop.data.model.Usuario;
import com.umsa.tilcayoshop.data.repository.AuthRepository;
import com.umsa.tilcayoshop.data.repository.PedidoRepository;
import com.umsa.tilcayoshop.databinding.DialogComprobanteBinding;
import com.umsa.tilcayoshop.databinding.FragmentPedidosBinding;
import com.umsa.tilcayoshop.databinding.ItemPedidoBinding;
import com.umsa.tilcayoshop.ui.vendedor.PerfilVendedorBottomSheet;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Pedidos con pestañas, filtros de comprador y verificación de pagos. */
public class PedidosFragment extends Fragment implements RealtimeManager.ChangeListener {

    private FragmentPedidosBinding binding;
    private SessionManager session;
    private PedidoRepository repositorio;
    private final List<Pedido> pedidos = new ArrayList<>();
    private PedidoAdapter adapter;
    private boolean modoVentas = false;
    // 0 por pagar, 1 historial, 2 en live, 3 todos
    private int filtroCompras = 0;
    private final Map<String, Usuario> mapaUsuarios = new HashMap<>();
    private final Map<String, Articulo> mapaArticulos = new HashMap<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentPedidosBinding.inflate(inflater, container, false);
        session = new SessionManager(requireContext());
        repositorio = new PedidoRepository(requireContext());
        Bundle args = getArguments();
        if (args != null) modoVentas = args.getBoolean("modoVentas", false);

        adapter = new PedidoAdapter();
        binding.pedidosRecycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.pedidosRecycler.setAdapter(adapter);

        binding.tabCompras.setOnClickListener(v -> cambiarModo(false));
        binding.tabVentas.setOnClickListener(v -> cambiarModo(true));
        binding.filtroPorPagarBtn.setOnClickListener(v -> setFiltro(0));
        binding.filtroHistorialBtn.setOnClickListener(v -> setFiltro(1));
        binding.filtroGanadosBtn.setOnClickListener(v -> setFiltro(2));
        binding.filtroTodosBtn.setOnClickListener(v -> setFiltro(3));
        com.umsa.tilcayoshop.core.ui.SpringMotionHelper.attachPressSpring(
                binding.tabCompras, binding.tabVentas,
                binding.filtroPorPagarBtn, binding.filtroHistorialBtn,
                binding.filtroGanadosBtn, binding.filtroTodosBtn);

        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(
                binding.pedidosRoot, (v, windowInsets) -> {
                    androidx.core.graphics.Insets bars = windowInsets.getInsets(
                            androidx.core.view.WindowInsetsCompat.Type.systemBars());
                    int side = com.umsa.tilcayoshop.core.ui.EdgeToEdgeHelper.dpToPx(requireContext(), 16f);
                    int top = bars.top + com.umsa.tilcayoshop.core.ui.EdgeToEdgeHelper.dpToPx(requireContext(), 80f);
                    v.setPaddingRelative(side, top, side, 0);
                    int bottom = bars.bottom + com.umsa.tilcayoshop.core.ui.EdgeToEdgeHelper.dpToPx(requireContext(), 108f);
                    binding.pedidosRecycler.setPadding(0, 0, 0, bottom);
                    return windowInsets;
                });

        actualizarTabs();
        actualizarFiltros();
        cargar();
        return binding.getRoot();
    }

    @Override
    public void onStart() {
        super.onStart();
        RealtimeManager.get().addListener(this);
    }

    @Override
    public void onStop() {
        RealtimeManager.get().removeListener(this);
        super.onStop();
    }

    private void actualizarTabs() {
        if (binding == null || !isAdded()) return;
        int active = androidx.core.content.ContextCompat.getColor(requireContext(), R.color.accent_cyan);
        int inactive = androidx.core.content.ContextCompat.getColor(requireContext(), R.color.text_secondary);
        binding.tabVentas.setBackgroundResource(modoVentas
                ? R.drawable.bg_chip_selected : R.color.transparent);
        binding.tabCompras.setBackgroundResource(modoVentas
                ? R.color.transparent : R.drawable.bg_chip_selected);
        binding.tabVentas.setTextColor(modoVentas ? active : inactive);
        binding.tabCompras.setTextColor(modoVentas ? inactive : active);
        binding.tabVentas.setTypeface(null,
                modoVentas ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
        binding.tabCompras.setTypeface(null,
                modoVentas ? android.graphics.Typeface.NORMAL : android.graphics.Typeface.BOLD);
    }

    private void cambiarModo(boolean ventas) {
        modoVentas = ventas;
        actualizarTabs();
        actualizarFiltros();
        cargar();
    }

    private void setFiltro(int filtro) {
        filtroCompras = filtro;
        actualizarFiltros();
        if (adapter != null) adapter.notifyDataSetChanged();
        if (binding != null && pedidos.isEmpty()) {
            binding.pedidosVacio.setVisibility(View.VISIBLE);
        }
    }

    private void actualizarFiltros() {
        if (binding == null || !isAdded() || getView() == null) return;
        binding.filtrosCompras.setVisibility(modoVentas ? View.GONE : View.VISIBLE);
        int active = androidx.core.content.ContextCompat.getColor(requireContext(), R.color.accent_cyan);
        int inactive = androidx.core.content.ContextCompat.getColor(requireContext(), R.color.text_secondary);
        int[] ids = {R.id.filtroPorPagarBtn, R.id.filtroHistorialBtn,
                R.id.filtroGanadosBtn, R.id.filtroTodosBtn};
        for (int i = 0; i < ids.length; i++) {
            Button b = getView().findViewById(ids[i]);
            if (b != null) {
                boolean sel = (i == filtroCompras);
                b.setBackgroundResource(sel ? R.drawable.bg_chip_selected : R.drawable.bg_chip);
                b.setTextColor(sel ? active : inactive);
                b.setTypeface(null, sel ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
            }
        }
    }

    private boolean pasaFiltro(Pedido p) {
        if (p == null) return false;
        if (modoVentas) return true;
        String origen = p.origenCompra == null ? "" : p.origenCompra;
        String estado = p.estadoPedido == null ? "" : p.estadoPedido;
        switch (filtroCompras) {
            case 0:
                return "PENDIENTE_PAGO".equals(estado) || "VERIFICANDO_PAGO".equals(estado);
            case 1:
                return "PAGADO".equals(estado) || "ENVIADO".equals(estado)
                        || "ENTREGADO".equals(estado) || "CANCELADO".equals(estado);
            case 2:
                return "LIVE".equalsIgnoreCase(origen);
            default:
                return true;
        }
    }

    private void cargar() {
        if (binding == null || !isAdded()) return;
        if (session.esInvitado() || session.getIdUsuario().isEmpty()) {
            binding.pedidosVacio.setVisibility(View.VISIBLE);
            binding.pedidosVacio.setText("Inicia sesion para ver tus pedidos");
            return;
        }
        binding.pedidosLoading.setVisibility(View.VISIBLE);
        cargarCatalogo();
        ApiCallback<List<Pedido>> cb = new ApiCallback<List<Pedido>>() {
            @Override
            public void onSuccess(List<Pedido> resultado) {
                if (binding == null || !isAdded()) return;
                binding.pedidosLoading.setVisibility(View.GONE);
                pedidos.clear();
                if (resultado != null) {
                    for (Pedido p : resultado) {
                        if (p == null) continue;
                        if ((!modoVentas || (p.idVendedor != null
                                && p.idVendedor.equals(session.getIdUsuario())))
                                && pasaFiltro(p)) {
                            pedidos.add(p);
                        }
                    }
                }
                adapter.notifyDataSetChanged();
                binding.pedidosVacio.setVisibility(pedidos.isEmpty() ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onError(String error) {
                if (binding == null || !isAdded()) return;
                binding.pedidosLoading.setVisibility(View.GONE);
                Toast.makeText(requireContext(), error == null ? "Error" : error,
                        Toast.LENGTH_SHORT).show();
            }
        };
        if (modoVentas) repositorio.listarPorVendedor(session.getIdUsuario(), cb);
        else repositorio.listarPorComprador(session.getIdUsuario(), cb);
    }

    private void cargarCatalogo() {
        repositorio.cargarCatalogo(new ApiCallback<PedidoRepository.CatalogoDatos>() {
            @Override
            public void onSuccess(PedidoRepository.CatalogoDatos datos) {
                if (!isAdded() || datos == null) return;
                mapaUsuarios.clear();
                mapaUsuarios.putAll(datos.mapaUsuarios);
                mapaArticulos.clear();
                mapaArticulos.putAll(datos.mapaArticulos);
                if (adapter != null) adapter.notifyDataSetChanged();
            }

            @Override
            public void onError(String error) {
                // Las tarjetas se renderizan con datos parciales.
            }
        });
    }

    private void abrirPerfilContraparte(Pedido p) {
        if (p == null || !isAdded()) return;
        if (modoVentas) {
            if (!TextUtils.isEmpty(p.idComprador)) {
                PerfilUsuarioDialog.newInstance(p.idComprador)
                        .show(getChildFragmentManager(), "perfilComprador");
            }
        } else {
            if (!TextUtils.isEmpty(p.idVendedor)) {
                PerfilVendedorBottomSheet.newInstance(p.idVendedor)
                        .show(getChildFragmentManager(), "perfilVendedor");
            }
        }
    }

    private void verComprobante(String url) {
        if (!isAdded()) return;
        if (TextUtils.isEmpty(url)) {
            Toast.makeText(requireContext(), "El comprobante aun no fue subido",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        DialogComprobanteBinding d = DialogComprobanteBinding.inflate(LayoutInflater.from(requireContext()));
        AlertDialog dialog = new AlertDialog.Builder(requireContext()).setView(d.getRoot()).create();
        Glide.with(this).load(url).fitCenter().placeholder(R.drawable.ic_camera)
                .into(d.comprobanteImagen);
        com.umsa.tilcayoshop.core.ui.SpringMotionHelper.attachPressSpring(d.comprobanteCerrarBtn);
        d.comprobanteCerrarBtn.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
        GlassDialogHelper.stylizeDialogWindow(requireContext(), dialog, d.getRoot());
    }

    private void verQR(Pedido p) {
        if (p == null || !isAdded()) return;
        PagoQrBottomSheet.newInstance(p.id, p.montoFinal, p.codigoQrData, p.idVendedor)
                .show(getChildFragmentManager(), "pagoqr");
    }

    private void abrirWhatsapp(Pedido p) {
        if (p == null || !isAdded()) return;
        String otroId = modoVentas ? p.idComprador : p.idVendedor;
        if (TextUtils.isEmpty(otroId)) {
            Toast.makeText(requireContext(), "Contacto no disponible", Toast.LENGTH_SHORT).show();
            return;
        }
        new AuthRepository(requireContext()).obtenerPerfil(otroId, new ApiCallback<Usuario>() {
            @Override
            public void onSuccess(Usuario u) {
                if (!isAdded()) return;
                if (u == null || TextUtils.isEmpty(u.telefonoWhatsapp)) {
                    Toast.makeText(requireContext(), "El contacto no registró WhatsApp",
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                String nombre = modoVentas ? u.nombre : u.nombreTiendaOCorreo();
                String texto = "Hola " + (TextUtils.isEmpty(nombre) ? "" : nombre)
                        + ", sobre el pedido #" + corto(p.id) + " de Tilcayo Shop por Bs "
                        + (long) p.montoFinal + ". Quisiera coordinar el pago y la entrega.";
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(
                            "https://wa.me/" + u.telefonoWhatsapp + "?text=" + Uri.encode(texto))));
                } catch (Exception e) {
                    Toast.makeText(requireContext(), "No se pudo abrir WhatsApp",
                            Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onError(String error) {
                if (isAdded()) Toast.makeText(requireContext(), error == null ? "Error" : error,
                        Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void confirmar(Pedido pedido) {
        if (pedido == null || !isAdded()) return;
        GlassDialogHelper.confirmar(requireContext(), "Confirmar pago",
                "¿Confirmas que recibiste el pago de Bs " + (long) pedido.montoFinal + "?",
                () -> repositorio.confirmarPago(pedido.id, pedido.idArticulo,
                        new ApiCallback<String>() {
                            @Override
                            public void onSuccess(String result) {
                                if (!isAdded()) return;
                                Toast.makeText(requireContext(), "Pago confirmado",
                                        Toast.LENGTH_SHORT).show();
                                cargar();
                            }

                            @Override
                            public void onError(String error) {
                                if (isAdded()) Toast.makeText(requireContext(),
                                        error == null ? "Error" : error, Toast.LENGTH_SHORT).show();
                            }
                        }));
    }

    private void rechazar(Pedido pedido) {
        if (pedido == null || !isAdded()) return;
        GlassDialogHelper.confirmar(requireContext(), "Rechazar comprobante",
                "¿El comprobante no es valido? El comprador podra volver a subirlo.",
                () -> repositorio.rechazarPago(pedido.id, new ApiCallback<String>() {
                    @Override
                    public void onSuccess(String result) {
                        if (isAdded()) {
                            Toast.makeText(requireContext(), "Comprobante rechazado",
                                    Toast.LENGTH_SHORT).show();
                            cargar();
                        }
                    }

                    @Override
                    public void onError(String error) {
                        if (isAdded()) Toast.makeText(requireContext(),
                                error == null ? "Error" : error, Toast.LENGTH_SHORT).show();
                    }
                }));
    }

    private void cambiarEstado(Pedido pedido) {
        if (pedido == null || !isAdded()) return;
        String estado = pedido.estadoPedido == null ? "" : pedido.estadoPedido;
        String siguiente;
        if ("PAGADO".equals(estado)) siguiente = "ENVIADO";
        else if ("ENVIADO".equals(estado)) siguiente = "ENTREGADO";
        else return;
        final String destino = siguiente;
        repositorio.actualizarEstado(pedido.id, destino, new ApiCallback<String>() {
            @Override
            public void onSuccess(String result) {
                if (!isAdded()) return;
                Toast.makeText(requireContext(), "Estado: " + destino, Toast.LENGTH_SHORT).show();
                cargar();
            }

            @Override
            public void onError(String error) {
                if (isAdded()) Toast.makeText(requireContext(),
                        error == null ? "Error" : error, Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public void onCambio(String tabla, String evento, JsonObject registro) {
        if ("pedidos".equals(tabla) && isAdded()) cargar();
    }

    private static String corto(String id) {
        if (TextUtils.isEmpty(id)) return "----";
        return id.substring(Math.max(0, id.length() - 6));
    }

    private class PedidoAdapter extends androidx.recyclerview.widget.RecyclerView.Adapter<PedidoAdapter.VH> {

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemPedidoBinding.inflate(LayoutInflater.from(parent.getContext()),
                    parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            if (binding == null || !isAdded()) return;
            Pedido p = pedidos.get(position);
            if (p == null) return;
            ItemPedidoBinding b = h.binding;
            Articulo articulo = mapaArticulos.get(p.idArticulo);
            String tituloArticulo = articulo == null || TextUtils.isEmpty(articulo.titulo)
                    ? "Pedido #" + corto(p.id) : articulo.titulo;
            b.pedidoTitulo.setText(tituloArticulo);
            if (articulo != null && !TextUtils.isEmpty(articulo.imagenUrl)) {
                Glide.with(h.itemView).load(articulo.imagenUrl).centerCrop()
                        .placeholder(R.drawable.ic_logo_tilcayo)
                        .into(b.pedidoArticuloImagen);
            } else {
                b.pedidoArticuloImagen.setImageResource(R.drawable.ic_logo_tilcayo);
            }

            String idContraparte = modoVentas ? p.idComprador : p.idVendedor;
            Usuario contraparte = mapaUsuarios.get(idContraparte);
            String prefijo = modoVentas ? "Comprador: " : "Vendedor: ";
            String nombreContraparte = "—";
            if (contraparte != null) {
                nombreContraparte = modoVentas
                        ? (TextUtils.isEmpty(contraparte.nombre)
                        ? "Comprador" : contraparte.nombre)
                        : contraparte.nombreTiendaOCorreo();
            }
            String tiktok = contraparte == null || TextUtils.isEmpty(contraparte.tiktokUsername)
                    ? "" : " · @" + contraparte.tiktokUsername;
            b.pedidoContraparteNombre.setText(prefijo + nombreContraparte + tiktok);
            if (contraparte != null && !TextUtils.isEmpty(contraparte.fotoUrl)) {
                Glide.with(h.itemView).load(contraparte.fotoUrl).circleCrop()
                        .placeholder(R.drawable.ic_logo_tilcayo)
                        .into(b.pedidoContraparteAvatar);
            } else {
                b.pedidoContraparteAvatar.setImageResource(R.drawable.ic_logo_tilcayo);
            }
            View.OnClickListener verPerfil = v -> abrirPerfilContraparte(p);
            b.pedidoContraparteRow.setOnClickListener(verPerfil);
            b.pedidoContraparteAvatar.setOnClickListener(verPerfil);
            b.pedidoContraparteNombre.setOnClickListener(verPerfil);

            b.pedidoMonto.setText("Bs " + (long) p.montoFinal);
            b.pedidoFecha.setText(FechaUtil.aTextoFechaHora(p.creadoEn));
            String estado = p.estadoPedido == null ? "" : p.estadoPedido;
            b.pedidoEstado.setText(estado.isEmpty() ? "PENDIENTE_PAGO" : estado);
            boolean verificando = "VERIFICANDO_PAGO".equals(estado);
            boolean critico = "PENDIENTE_PAGO".equals(estado) || "CANCELADO".equals(estado)
                    || verificando;
            b.pedidoEstado.setBackgroundResource(verificando
                    ? R.drawable.bg_badge_gold
                    : (critico ? R.drawable.bg_badge_magenta : R.drawable.bg_badge_cyan));
            b.pedidoEstado.setTextColor(getResources().getColor(verificando
                    ? R.color.neon_gold : (critico ? R.color.neon_magenta : R.color.neon_cyan)));

            b.pedidoAccionPrincipal.setVisibility(View.VISIBLE);
            b.pedidoAccionPrincipal.setEnabled(true);
            b.pedidoAccionSecundaria.setVisibility(View.GONE);
            b.pedidoAccionTercera.setVisibility(View.GONE);
            b.pedidoAviso.setVisibility(verificando ? View.VISIBLE : View.GONE);

            if (modoVentas) {
                b.pedidoAccionSecundaria.setVisibility(View.VISIBLE);
                b.pedidoAccionSecundaria.setText("👁 Ver Comprobante");
                b.pedidoAccionSecundaria.setOnClickListener(v ->
                        verComprobante(p.comprobanteUrl));
                if ("PENDIENTE_PAGO".equals(estado) || verificando) {
                    b.pedidoAccionPrincipal.setText("✅ Confirmar Pago");
                    b.pedidoAccionPrincipal.setOnClickListener(v -> confirmar(p));
                    b.pedidoAccionTercera.setVisibility(View.VISIBLE);
                    b.pedidoAccionTercera.setText("❌ Rechazar");
                    b.pedidoAccionTercera.setOnClickListener(v -> rechazar(p));
                } else if ("PAGADO".equals(estado)) {
                    b.pedidoAccionPrincipal.setText("🚚 Marcar como Enviado");
                    b.pedidoAccionPrincipal.setOnClickListener(v -> cambiarEstado(p));
                } else if ("ENVIADO".equals(estado)) {
                    b.pedidoAccionPrincipal.setText("📦 Marcar Entregado");
                    b.pedidoAccionPrincipal.setOnClickListener(v -> cambiarEstado(p));
                } else {
                    b.pedidoAccionPrincipal.setText(estado.isEmpty() ? "Pedido" : estado);
                    b.pedidoAccionPrincipal.setEnabled(false);
                }
            } else {
                if ("ENTREGADO".equals(estado)) {
                    b.pedidoAccionPrincipal.setText("Calificar Vendedor");
                    b.pedidoAccionPrincipal.setOnClickListener(v ->
                            CalificarVendedorDialog.newInstance(p.id, p.idVendedor, p.idComprador)
                                    .show(getChildFragmentManager(), "calificar"));
                } else if ("PENDIENTE_PAGO".equals(estado)) {
                    b.pedidoAccionPrincipal.setText("Ver QR y Subir Comprobante");
                    b.pedidoAccionPrincipal.setOnClickListener(v -> verQR(p));
                } else {
                    b.pedidoAccionPrincipal.setText(verificando
                            ? "Ver mi comprobante" : "Estado: " + estado);
                    b.pedidoAccionPrincipal.setOnClickListener(v ->
                            verComprobante(p.comprobanteUrl));
                }
            }
            String otroId = modoVentas ? p.idComprador : p.idVendedor;
            String otroNombre = modoVentas ? "Comprador" : "Vendedor";
            b.pedidoChatBtn.setOnClickListener(v -> ChatPedidoBottomSheet
                    .newInstance(p.id, otroId, otroNombre)
                    .show(getChildFragmentManager(), "chatpedido"));
            b.pedidoWhatsappBtn.setOnClickListener(v -> abrirWhatsapp(p));
            b.pedidoQrBtn.setOnClickListener(v -> {
                if (TextUtils.isEmpty(p.comprobanteUrl)
                        && "PENDIENTE_PAGO".equals(estado)) {
                    verQR(p);
                } else {
                    verComprobante(p.comprobanteUrl);
                }
            });
        }

        @Override
        public int getItemCount() {
            return pedidos.size();
        }

        class VH extends androidx.recyclerview.widget.RecyclerView.ViewHolder {
            final ItemPedidoBinding binding;

            VH(ItemPedidoBinding b) {
                super(b.getRoot());
                binding = b;
            }
        }
    }
}
