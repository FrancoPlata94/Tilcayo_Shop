package com.umsa.tilcayoshop.ui.inicio;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.gson.JsonObject;
import com.umsa.tilcayoshop.R;
import com.umsa.tilcayoshop.core.config.RealtimeManager;
import com.umsa.tilcayoshop.core.session.SessionManager;
import com.umsa.tilcayoshop.core.ui.GlassDialogHelper;
import com.umsa.tilcayoshop.core.util.ApiCallback;
import com.umsa.tilcayoshop.data.model.SalaTransmision;
import com.umsa.tilcayoshop.data.model.Usuario;
import com.umsa.tilcayoshop.data.repository.AuthRepository;
import com.umsa.tilcayoshop.data.repository.SalaSubastaRepository;
import com.umsa.tilcayoshop.databinding.DialogCrearSalaBinding;
import com.umsa.tilcayoshop.databinding.FragmentInicioBinding;
import com.umsa.tilcayoshop.databinding.ItemSalaBinding;
import com.umsa.tilcayoshop.ui.live.SalaEnVivoActivity;
import com.umsa.tilcayoshop.ui.live.TikTokLiveManager;
import com.umsa.tilcayoshop.ui.vendedor.FichaVendedorDialog;
import com.umsa.tilcayoshop.ui.vendedor.PerfilVendedorBottomSheet;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Salas activas, mis salas (vendedor) y ficha pública del vendedor. */
public class InicioFragment extends Fragment implements RealtimeManager.ChangeListener {

    private FragmentInicioBinding binding;
    private SessionManager session;
    private SalaSubastaRepository repositorio;
    private AuthRepository authRepo;
    private final List<SalaTransmision> salas = new ArrayList<>();
    private final List<SalaTransmision> misSalas = new ArrayList<>();
    private final Map<String, Usuario> vendedores = new HashMap<>();
    private SalaAdapter adapter;
    private SalaAdapter misAdapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentInicioBinding.inflate(inflater, container, false);
        session = new SessionManager(requireContext());
        repositorio = new SalaSubastaRepository(requireContext());
        authRepo = new AuthRepository(requireContext());

        adapter = new SalaAdapter(false);
        binding.salasRecycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.salasRecycler.setAdapter(adapter);

        misAdapter = new SalaAdapter(true);
        binding.misSalasRecycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.misSalasRecycler.setAdapter(misAdapter);

        boolean vendedor = session.esVendedor() && !session.esInvitado();
        binding.misSalasTitulo.setVisibility(vendedor ? View.VISIBLE : View.GONE);
        binding.misSalasRecycler.setVisibility(vendedor ? View.VISIBLE : View.GONE);
        binding.crearSalaBtn.setVisibility(vendedor ? View.VISIBLE : View.GONE);
        binding.crearSalaBtn.setOnClickListener(v -> FichaVendedorDialog.verificar(
                requireContext(), session, getChildFragmentManager(), this::mostrarCrearSala));
        com.umsa.tilcayoshop.core.ui.SpringMotionHelper.attachPressSpring(binding.crearSalaBtn);
        com.umsa.tilcayoshop.core.ui.EdgeToEdgeHelper.applyScrollableContentInsets(
                binding.inicioScroll, 80, 108);

        int offsetStart = com.umsa.tilcayoshop.core.ui.EdgeToEdgeHelper.dpToPx(requireContext(), 76f);
        int offsetEnd = com.umsa.tilcayoshop.core.ui.EdgeToEdgeHelper.dpToPx(requireContext(), 132f);
        binding.refrescarSalas.setProgressViewOffset(false, offsetStart, offsetEnd);
        binding.refrescarSalas.setProgressBackgroundColorSchemeColor(
                androidx.core.content.ContextCompat.getColor(requireContext(), R.color.surface_card));
        binding.refrescarSalas.setColorSchemeColors(
                androidx.core.content.ContextCompat.getColor(requireContext(), R.color.accent_cyan));
        binding.refrescarSalas.setOnRefreshListener(this::cargar);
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

    private void cargar() {
        if (binding == null || !isAdded()) return;
        binding.cargandoSalas.setVisibility(View.VISIBLE);
        repositorio.listarSalasActivas(new ApiCallback<List<SalaTransmision>>() {
            @Override
            public void onSuccess(List<SalaTransmision> resultado) {
                if (binding == null || !isAdded()) return;
                binding.refrescarSalas.setRefreshing(false);
                binding.cargandoSalas.setVisibility(View.GONE);
                salas.clear();
                if (resultado != null) {
                    for (SalaTransmision s : resultado) if (s != null) salas.add(s);
                }
                adapter.notifyDataSetChanged();
                binding.salasVacio.setVisibility(salas.isEmpty() ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onError(String error) {
                if (binding == null || !isAdded()) return;
                binding.refrescarSalas.setRefreshing(false);
                binding.cargandoSalas.setVisibility(View.GONE);
                binding.salasVacio.setVisibility(View.VISIBLE);
                Toast.makeText(requireContext(), error == null ? "Error" : error,
                        Toast.LENGTH_SHORT).show();
            }
        });
        if (session.esVendedor() && !session.esInvitado()) cargarMisSalas();
    }

    private void cargarMisSalas() {
        if (binding == null || !isAdded()) return;
        repositorio.listarMisSalas(session.getIdUsuario(), new ApiCallback<List<SalaTransmision>>() {
            @Override
            public void onSuccess(List<SalaTransmision> resultado) {
                if (binding == null || !isAdded()) return;
                misSalas.clear();
                if (resultado != null) {
                    for (SalaTransmision s : resultado) if (s != null) misSalas.add(s);
                }
                misAdapter.notifyDataSetChanged();
                binding.misSalasVacio.setVisibility(misSalas.isEmpty() ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onError(String error) {
                if (binding == null || !isAdded()) return;
                binding.misSalasVacio.setVisibility(View.VISIBLE);
            }
        });
    }

    private void pararSala(SalaTransmision sala) {
        if (sala == null || !isAdded()) return;
        GlassDialogHelper.confirmar(requireContext(), "Parar sala",
                "¿Finalizar la sala '" + (TextUtils.isEmpty(sala.titulo)
                        ? "en vivo" : sala.titulo)
                        + "'? La sala desaparecerá del listado principal.",
                () -> repositorio.finalizarSala(sala.id, new ApiCallback<String>() {
                    @Override
                    public void onSuccess(String result) {
                        if (!isAdded()) return;
                        Toast.makeText(requireContext(), "Sala finalizada", Toast.LENGTH_SHORT).show();
                        cargar();
                    }

                    @Override
                    public void onError(String error) {
                        if (isAdded()) Toast.makeText(requireContext(),
                                error == null ? "Error" : error, Toast.LENGTH_SHORT).show();
                    }
                }));
    }

    private void mostrarCrearSala() {
        if (!isAdded()) return;
        DialogCrearSalaBinding dialogBinding =
                DialogCrearSalaBinding.inflate(LayoutInflater.from(requireContext()));
        String tiktokGuardado = session.getTiktokUsername();
        if (TextUtils.isEmpty(tiktokGuardado)) tiktokGuardado = "@" + session.getNombre();
        dialogBinding.salaTiktokInput.setText(tiktokGuardado);
        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setView(dialogBinding.getRoot()).create();
        com.umsa.tilcayoshop.core.ui.SpringMotionHelper.attachPressSpring(
                dialogBinding.salaCrearConfirmBtn);
        dialogBinding.salaCrearConfirmBtn.setOnClickListener(v -> {
            String tiktok = TikTokLiveManager.normalizarUsuario(
                    dialogBinding.salaTiktokInput.getText().toString());
            String titulo = dialogBinding.salaTituloInput.getText().toString().trim();
            if (TextUtils.isEmpty(tiktok)) {
                dialogBinding.salaTiktokInput.setError("Ingresa tu usuario de TikTok");
                return;
            }
            if (TextUtils.isEmpty(titulo)) titulo = "Subasta Tilcayo de @" + tiktok;
            dialog.dismiss();
            session.actualizarPerfil(session.getNombre(), tiktok, "VENDEDOR");
            repositorio.crearSala(session.getIdUsuario(), tiktok, titulo,
                    new ApiCallback<SalaTransmision>() {
                        @Override
                        public void onSuccess(SalaTransmision sala) {
                            if (!isAdded()) return;
                            if (sala == null) {
                                Toast.makeText(requireContext(), "No se pudo crear la sala",
                                        Toast.LENGTH_SHORT).show();
                                return;
                            }
                            abrirSala(sala);
                        }

                        @Override
                        public void onError(String error) {
                            if (isAdded()) GlassDialogHelper.mostrarMensaje(requireContext(),
                                    "Error", error == null ? "Error" : error);
                        }
                    });
        });
        dialog.show();
        GlassDialogHelper.stylizeDialogWindow(requireContext(), dialog, dialogBinding.getRoot());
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
        if ("salas_transmision".equals(tabla) && isAdded()) cargar();
    }

    private void pintarVendedor(ItemSalaBinding b, SalaTransmision sala) {
        if (b == null || !isAdded()) return;
        b.salaUsuario.setText("@" + (TextUtils.isEmpty(sala.tiktokUsername)
                ? "vendedor" : sala.tiktokUsername) + " · Cargando...");
        Usuario cached = vendedores.get(sala.idVendedor);
        if (cached != null) {
            aplicarVendedor(b, sala, cached);
            return;
        }
        authRepo.obtenerPerfil(sala.idVendedor, new ApiCallback<Usuario>() {
            @Override
            public void onSuccess(Usuario u) {
                if (b == null || !isAdded()) return;
                if (u != null) vendedores.put(sala.idVendedor, u);
                aplicarVendedor(b, sala, u);
            }

            @Override
            public void onError(String error) {
                if (b != null && isAdded()) {
                    b.salaUsuario.setText("@" + (TextUtils.isEmpty(sala.tiktokUsername)
                            ? "vendedor" : sala.tiktokUsername));
                }
            }
        });
    }

    private void aplicarVendedor(ItemSalaBinding b, SalaTransmision sala, Usuario u) {
        if (b == null || !isAdded()) return;
        String tiktok = TextUtils.isEmpty(sala.tiktokUsername) ? "" : "@" + sala.tiktokUsername;
        String nombre = u == null ? "Vendedor" : u.nombreTiendaOCorreo();
        b.salaUsuario.setText(nombre + " · " + tiktok);
    }

    private class SalaAdapter extends androidx.recyclerview.widget.RecyclerView.Adapter<SalaAdapter.VH> {

        private final boolean modoMisSalas;

        SalaAdapter(boolean modoMisSalas) {
            this.modoMisSalas = modoMisSalas;
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemSalaBinding.inflate(LayoutInflater.from(parent.getContext()),
                    parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            if (binding == null || !isAdded()) return;
            List<SalaTransmision> fuente = modoMisSalas ? misSalas : salas;
            SalaTransmision sala = fuente.get(position);
            if (sala == null) return;
            ItemSalaBinding b = h.binding;
            b.salaTitulo.setText(TextUtils.isEmpty(sala.titulo) ? "Sala Tilcayo" : sala.titulo);
            boolean vivo = sala.estaEnVivo();
            b.salaEstado.setText(vivo ? "EN VIVO" : sala.estado);
            b.salaEstado.setBackgroundResource(vivo
                    ? R.drawable.bg_badge_magenta : R.drawable.bg_badge_cyan);
            b.salaEntrarBtn.setText(modoMisSalas ? "Entrar a Controlar" : "Ir al Live");
            b.salaEntrarBtn.setOnClickListener(v -> abrirSala(sala));
            b.salaPararBtn.setVisibility(modoMisSalas ? View.VISIBLE : View.GONE);
            b.salaPararBtn.setOnClickListener(v -> pararSala(sala));
            pintarVendedor(b, sala);
            b.salaUsuario.setOnClickListener(v -> {
                if (!TextUtils.isEmpty(sala.idVendedor)) {
                    PerfilVendedorBottomSheet.newInstance(sala.idVendedor)
                            .show(getChildFragmentManager(), "perfilVendedor");
                }
            });
        }

        @Override
        public int getItemCount() {
            return modoMisSalas ? misSalas.size() : salas.size();
        }

        class VH extends androidx.recyclerview.widget.RecyclerView.ViewHolder {
            final ItemSalaBinding binding;

            VH(ItemSalaBinding b) {
                super(b.getRoot());
                binding = b;
            }
        }
    }
}
