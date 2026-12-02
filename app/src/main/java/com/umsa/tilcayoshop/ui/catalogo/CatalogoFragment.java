package com.umsa.tilcayoshop.ui.catalogo;

import android.content.Intent;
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
import androidx.recyclerview.widget.GridLayoutManager;

import com.bumptech.glide.Glide;
import com.google.gson.JsonObject;
import com.umsa.tilcayoshop.R;
import com.umsa.tilcayoshop.core.config.RealtimeManager;
import com.umsa.tilcayoshop.core.session.SessionManager;
import com.umsa.tilcayoshop.core.ui.GlassDialogHelper;
import com.umsa.tilcayoshop.core.util.ApiCallback;
import com.umsa.tilcayoshop.data.model.Articulo;
import com.umsa.tilcayoshop.data.model.Pedido;
import com.umsa.tilcayoshop.data.model.SalaTransmision;
import com.umsa.tilcayoshop.data.model.Usuario;
import com.umsa.tilcayoshop.data.repository.ArticuloRepository;
import com.umsa.tilcayoshop.data.repository.AuthRepository;
import com.umsa.tilcayoshop.data.repository.PedidoRepository;
import com.umsa.tilcayoshop.data.repository.SalaSubastaRepository;
import com.umsa.tilcayoshop.databinding.FragmentCatalogoBinding;
import com.umsa.tilcayoshop.databinding.ItemArticuloBinding;
import com.umsa.tilcayoshop.ui.live.SalaEnVivoActivity;
import com.umsa.tilcayoshop.ui.pedidos.PagoQrBottomSheet;
import com.umsa.tilcayoshop.ui.vendedor.FichaVendedorDialog;
import com.umsa.tilcayoshop.ui.vendedor.PerfilVendedorBottomSheet;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Catálogo multicategoría con grilla, filtros, publicación y vitrina del vendedor. */
public class CatalogoFragment extends Fragment implements RealtimeManager.ChangeListener {

    private static final String MIS_ARTICULOS = "MIS_ARTICULOS";

    private FragmentCatalogoBinding binding;
    private SessionManager session;
    private ArticuloRepository articulosRepo;
    private PedidoRepository pedidosRepo;
    private SalaSubastaRepository salasRepo;
    private AuthRepository authRepo;
    private final List<Articulo> articulos = new ArrayList<>();
    private ArticuloAdapter adapter;
    private Button[] chips;
    private String[] claves;
    private String categoriaActual = "TODO";
    private final Map<String, Usuario> vendedores = new HashMap<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentCatalogoBinding.inflate(inflater, container, false);
        session = new SessionManager(requireContext());
        articulosRepo = new ArticuloRepository(requireContext());
        pedidosRepo = new PedidoRepository(requireContext());
        salasRepo = new SalaSubastaRepository(requireContext());
        authRepo = new AuthRepository(requireContext());

        Bundle args = getArguments();
        if (args != null && args.getBoolean("misArticulos", false)) {
            categoriaActual = MIS_ARTICULOS;
        }

        chips = new Button[]{binding.chipTodo, binding.chipRopa, binding.chipCelulares,
                binding.chipElectronica, binding.chipElectro, binding.chipCollares,
                binding.chipAccesorios, binding.chipPeluches, binding.chipOtros,
                binding.chipMisArticulos};
        claves = new String[]{"TODO", "ROPA", "CELULARES", "ELECTRONICA",
                "ELECTRODOMESTICOS", "COLLARES_JOYERIA", "ACCESORIOS", "PELUCHES",
                "OTROS", MIS_ARTICULOS};
        for (int i = 0; i < chips.length; i++) {
            final int indice = i;
            chips[i].setOnClickListener(v -> {
                categoriaActual = claves[indice];
                actualizarChips();
                cargar();
            });
        }

        adapter = new ArticuloAdapter();
        binding.articulosRecycler.setLayoutManager(new GridLayoutManager(requireContext(), 2));
        binding.articulosRecycler.setAdapter(adapter);

        View.OnClickListener publicar = v -> GlassDialogHelper.verificarAccesoRegistrado(
                requireContext(), session, () -> FichaVendedorDialog.verificar(
                        requireContext(), session, getChildFragmentManager(),
                        () -> new PublicarArticuloBottomSheet()
                                .show(getChildFragmentManager(), "publicar")));
        binding.publicarFab.setOnClickListener(publicar);
        binding.publicarBtn.setOnClickListener(publicar);
        com.umsa.tilcayoshop.core.ui.SpringMotionHelper.attachPressSpring(
                binding.publicarBtn, binding.publicarFab);
        com.umsa.tilcayoshop.core.ui.SpringMotionHelper.attachPressSpring(chips);

        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(
                binding.catalogoHeaderContainer, (v, windowInsets) -> {
                    androidx.core.graphics.Insets bars = windowInsets.getInsets(
                            androidx.core.view.WindowInsetsCompat.Type.systemBars());
                    int side = com.umsa.tilcayoshop.core.ui.EdgeToEdgeHelper.dpToPx(requireContext(), 14f);
                    int top = bars.top + com.umsa.tilcayoshop.core.ui.EdgeToEdgeHelper.dpToPx(requireContext(), 80f);
                    v.setPaddingRelative(side, top, side, 0);
                    int bottom = bars.bottom + com.umsa.tilcayoshop.core.ui.EdgeToEdgeHelper.dpToPx(requireContext(), 108f);
                    binding.articulosRecycler.setPadding(0, 0, 0, bottom);
                    return windowInsets;
                });

        int offsetStart = com.umsa.tilcayoshop.core.ui.EdgeToEdgeHelper.dpToPx(requireContext(), 76f);
        int offsetEnd = com.umsa.tilcayoshop.core.ui.EdgeToEdgeHelper.dpToPx(requireContext(), 132f);
        binding.refrescarArticulos.setProgressViewOffset(false, offsetStart, offsetEnd);
        binding.refrescarArticulos.setProgressBackgroundColorSchemeColor(
                androidx.core.content.ContextCompat.getColor(requireContext(), R.color.surface_card));
        binding.refrescarArticulos.setColorSchemeColors(
                androidx.core.content.ContextCompat.getColor(requireContext(), R.color.accent_cyan));
        binding.refrescarArticulos.setOnRefreshListener(this::cargar);
        actualizarChips();
        cargar();
        return binding.getRoot();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (binding != null && isAdded()) cargar();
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

    private void actualizarChips() {
        if (binding == null || !isAdded()) return;
        int activeText = androidx.core.content.ContextCompat.getColor(requireContext(), R.color.accent_cyan);
        int inactiveText = androidx.core.content.ContextCompat.getColor(requireContext(), R.color.text_secondary);
        for (int i = 0; i < chips.length; i++) {
            boolean activo = claves[i].equals(categoriaActual);
            chips[i].setBackgroundResource(activo ? R.drawable.bg_chip_selected : R.drawable.bg_chip);
            chips[i].setTextColor(activo ? activeText : inactiveText);
            chips[i].setTypeface(null,
                    activo ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
        }
    }

    private void cargar() {
        if (binding == null || !isAdded()) return;
        binding.cargandoArticulos.setVisibility(View.VISIBLE);
        ApiCallback<List<Articulo>> cb = new ApiCallback<List<Articulo>>() {
            @Override
            public void onSuccess(List<Articulo> resultado) {
                if (binding == null || !isAdded()) return;
                binding.refrescarArticulos.setRefreshing(false);
                binding.cargandoArticulos.setVisibility(View.GONE);
                articulos.clear();
                if (resultado != null) {
                    for (Articulo a : resultado) if (a != null) articulos.add(a);
                }
                adapter.notifyDataSetChanged();
                binding.catalogoVacio.setVisibility(articulos.isEmpty() ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onError(String error) {
                if (binding == null || !isAdded()) return;
                binding.refrescarArticulos.setRefreshing(false);
                binding.cargandoArticulos.setVisibility(View.GONE);
                if (error != null && !error.toLowerCase().contains("failed")) {
                    Toast.makeText(requireContext(), error, Toast.LENGTH_SHORT).show();
                }
            }
        };
        if (MIS_ARTICULOS.equals(categoriaActual)) {
            if (session.esInvitado() || session.getIdUsuario().isEmpty()) {
                cb.onSuccess(new ArrayList<>());
                return;
            }
            articulosRepo.listarPorVendedor(session.getIdUsuario(), cb);
        } else {
            articulosRepo.listar(categoriaActual, cb);
        }
    }

    private void comprar(Articulo articulo) {
        if (articulo == null || !isAdded()) return;
        GlassDialogHelper.verificarAccesoRegistrado(requireContext(), session, () -> {
            String alias = TextUtils.isEmpty(session.getNombre())
                    ? "Comprador" : session.getNombre();
            pedidosRepo.comprarDirecto(articulo, session.getIdUsuario(), alias,
                    new ApiCallback<Pedido>() {
                        @Override
                        public void onSuccess(Pedido pedido) {
                            if (!isAdded()) return;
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
                                    "Compra", error == null ? "Error" : error);
                        }
                    });
        });
    }

    private void irASala() {
        if (!isAdded()) return;
        salasRepo.listarSalas(new ApiCallback<List<SalaTransmision>>() {
            @Override
            public void onSuccess(List<SalaTransmision> resultado) {
                if (!isAdded()) return;
                SalaTransmision elegida = null;
                if (resultado != null) {
                    for (SalaTransmision s : resultado) {
                        if (s != null && s.estaEnVivo()) {
                            elegida = s;
                            break;
                        }
                    }
                }
                if (elegida == null) {
                    GlassDialogHelper.mostrarMensaje(requireContext(), "Sala Live",
                            "No hay una sala en vivo en este momento. Vuelve pronto.");
                    return;
                }
                abrirSala(elegida);
            }

            @Override
            public void onError(String error) {
                if (isAdded()) GlassDialogHelper.mostrarMensaje(requireContext(), "Sala Live",
                        error == null ? "Error" : error);
            }
        });
    }

    private void abrirSala(SalaTransmision sala) {
        if (sala == null || !isAdded()) return;
        Intent intent = new Intent(requireContext(), SalaEnVivoActivity.class);
        intent.putExtra("salaId", sala.id);
        intent.putExtra("salaTitulo", sala.titulo);
        intent.putExtra("tiktokUsername", sala.tiktokUsername);
        intent.putExtra("idVendedor", sala.idVendedor);
        startActivity(intent);
    }

    @Override
    public void onCambio(String tabla, String evento, JsonObject registro) {
        if ("articulos".equals(tabla) && isAdded()) cargar();
    }

    private class ArticuloAdapter extends androidx.recyclerview.widget.RecyclerView.Adapter<ArticuloAdapter.VH> {

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemArticuloBinding.inflate(LayoutInflater.from(parent.getContext()),
                    parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            if (binding == null || !isAdded()) return;
            Articulo a = articulos.get(position);
            if (a == null) return;
            final ItemArticuloBinding b = h.binding;
            b.articuloTitulo.setText(seguro(a.titulo, "Artículo"));
            b.articuloCategoria.setText(nombreCategoria(a.categoria));
            b.articuloPrecio.setText("Bs " + (long) a.precioBase);
            b.articuloReserva.setVisibility(a.montoReserva > 0 ? View.VISIBLE : View.GONE);
            b.articuloReserva.setText("Adelanto: Bs " + (long) a.montoReserva);
            pintarVendedor(b, a);

            boolean bloqueado = a.estaBloqueado();
            boolean propio = !session.esInvitado() && !session.getIdUsuario().isEmpty()
                    && session.getIdUsuario().equals(a.idVendedor);
            boolean gestionar = propio && (MIS_ARTICULOS.equals(categoriaActual)
                    || session.esVendedor());

            int cyanColor = androidx.core.content.ContextCompat.getColor(requireContext(), R.color.accent_cyan);
            int neutralText = androidx.core.content.ContextCompat.getColor(requireContext(), R.color.text_primary);
            if (gestionar) {
                boolean directa = a.esDisponible();
                b.articuloBadge.setText(directa ? "VENTA DIRECTA" : "EN LIVE");
                b.articuloBadge.setBackgroundResource(directa
                        ? R.drawable.bg_badge_cyan : R.drawable.bg_badge_magenta);
                b.articuloBadge.setTextColor(directa ? cyanColor : neutralText);
            } else {
                b.articuloBadge.setText(bloqueado ? "RESERVADO · LIVE" : "DISPONIBLE");
                b.articuloBadge.setBackgroundResource(bloqueado
                        ? R.drawable.bg_badge_magenta : R.drawable.bg_badge_cyan);
                b.articuloBadge.setTextColor(bloqueado ? neutralText : cyanColor);
            }
            b.articuloCard.setBackgroundResource(R.drawable.bg_glass_card);
            com.umsa.tilcayoshop.core.ui.SpringMotionHelper.attachPressSpring(
                    b.articuloCard, b.articuloBoton);
            b.articuloOverlay.setVisibility(bloqueado ? View.VISIBLE : View.GONE);
            b.articuloCandado.setVisibility(bloqueado ? View.VISIBLE : View.GONE);

            b.articuloBoton.setVisibility(propio ? View.GONE : View.VISIBLE);
            b.articuloPropioBadge.setVisibility(propio && !gestionar ? View.VISIBLE : View.GONE);
            b.articuloAccionesPropio.setVisibility(gestionar ? View.VISIBLE : View.GONE);
            if (gestionar) {
                b.articuloEditarBtn.setOnClickListener(v ->
                        PublicarArticuloBottomSheet.newInstanceEditar(a)
                                .show(getChildFragmentManager(), "editar"));
                b.articuloEliminarBtn.setOnClickListener(v ->
                        GlassDialogHelper.confirmar(requireContext(), "Eliminar artículo",
                                "¿Eliminar '" + seguro(a.titulo, "este artículo")
                                        + "' de tu catálogo?", () ->
                                        articulosRepo.eliminar(a.id, new ApiCallback<String>() {
                                            @Override
                                            public void onSuccess(String result) {
                                                if (isAdded()) {
                                                    Toast.makeText(requireContext(),
                                                            "Artículo eliminado", Toast.LENGTH_SHORT).show();
                                                    cargar();
                                                }
                                            }

                                            @Override
                                            public void onError(String error) {
                                                if (isAdded()) Toast.makeText(requireContext(),
                                                        error == null ? "Error" : error,
                                                        Toast.LENGTH_SHORT).show();
                                            }
                                        })));
            }
            if (!propio) {
                b.articuloBoton.setText(bloqueado ? "Ir a Sala" : "Comprar Ya");
                b.articuloBoton.setOnClickListener(v -> {
                    if (bloqueado) irASala();
                    else comprar(a);
                });
            }
            h.itemView.setOnClickListener(v -> DetalleArticuloBottomSheet.newInstance(a)
                    .show(getChildFragmentManager(), "detalle"));
            b.articuloVendedor.setOnClickListener(v -> {
                if (!TextUtils.isEmpty(a.idVendedor)) {
                    PerfilVendedorBottomSheet.newInstance(a.idVendedor)
                            .show(getChildFragmentManager(), "perfilVendedor");
                }
            });
            if (!TextUtils.isEmpty(a.imagenUrl)) {
                Glide.with(h.itemView).load(a.imagenUrl).centerCrop()
                        .placeholder(R.drawable.ic_gift).into(b.articuloImagen);
            } else {
                b.articuloImagen.setImageResource(R.drawable.ic_gift);
            }
        }

        @Override
        public int getItemCount() {
            return articulos.size();
        }

        class VH extends androidx.recyclerview.widget.RecyclerView.ViewHolder {
            final ItemArticuloBinding binding;

            VH(ItemArticuloBinding b) {
                super(b.getRoot());
                binding = b;
            }
        }
    }

    private void pintarVendedor(ItemArticuloBinding binding, Articulo a) {
        if (binding == null || !isAdded()) return;
        binding.articuloVendedor.setText("🏪 Cargando vendedor...");
        Usuario cached = vendedores.get(a.idVendedor);
        if (cached != null) {
            mostrarVendedor(binding, cached);
            return;
        }
        authRepo.obtenerPerfil(a.idVendedor, new ApiCallback<Usuario>() {
            @Override
            public void onSuccess(Usuario u) {
                if (binding == null || !isAdded() || u == null) return;
                vendedores.put(a.idVendedor, u);
                mostrarVendedor(binding, u);
            }

            @Override
            public void onError(String error) {
                if (binding != null && isAdded()) {
                    binding.articuloVendedor.setText("🏪 Vendedor Tilcayo");
                }
            }
        });
    }

    private void mostrarVendedor(ItemArticuloBinding binding, Usuario u) {
        if (binding == null || !isAdded() || u == null) return;
        String ciudad = TextUtils.isEmpty(u.ciudad) ? "" : " · " + u.ciudad;
        binding.articuloVendedor.setText("🏪 " + u.nombreTiendaOCorreo() + ciudad + "  "
                + estrellas((int) Math.round(u.calificacionPromedio)));
    }

    private static String seguro(String valor, String defecto) {
        return TextUtils.isEmpty(valor) ? defecto : valor;
    }

    private static String estrellas(int n) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < 5; i++) s.append(i < n ? "★" : "☆");
        return s.toString();
    }

    private static String nombreCategoria(String categoria) {
        return com.umsa.tilcayoshop.data.repository.AsistenteRepository.nombreCategoria(categoria);
    }
}
