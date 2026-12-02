package com.umsa.tilcayoshop.ui.perfil;

import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.bumptech.glide.Glide;
import com.umsa.tilcayoshop.MainActivity;
import com.umsa.tilcayoshop.R;
import com.umsa.tilcayoshop.core.session.SessionManager;
import com.umsa.tilcayoshop.core.ui.GlassDialogHelper;
import com.umsa.tilcayoshop.core.util.ApiCallback;
import com.umsa.tilcayoshop.data.model.SalaTransmision;
import com.umsa.tilcayoshop.data.model.Usuario;
import com.umsa.tilcayoshop.data.repository.AuthRepository;
import com.umsa.tilcayoshop.data.repository.DashboardRepository;
import com.umsa.tilcayoshop.data.repository.DemoRepository;
import com.umsa.tilcayoshop.data.repository.SalaSubastaRepository;
import com.umsa.tilcayoshop.databinding.DialogCrearSalaBinding;
import com.umsa.tilcayoshop.databinding.FragmentPerfilBinding;
import com.umsa.tilcayoshop.ui.auth.LoginActivity;
import com.umsa.tilcayoshop.ui.catalogo.PublicarArticuloBottomSheet;
import com.umsa.tilcayoshop.ui.live.SalaEnVivoActivity;
import com.umsa.tilcayoshop.ui.live.TikTokLiveManager;
import com.umsa.tilcayoshop.ui.vendedor.FichaVendedorDialog;

/** Perfil editable: datos, QR de cobro, rol, datos de prueba y cierre de sesion. */
public class PerfilFragment extends Fragment {

    private FragmentPerfilBinding binding;
    private SessionManager session;
    private AuthRepository authRepo;
    private DemoRepository demoRepo;
    private DashboardRepository dashboardRepo;
    private SalaSubastaRepository salasRepo;
    private Usuario perfil;

    private final ActivityResultLauncher<String> selectorQr =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) subirQr(uri);
            });

    private final ActivityResultLauncher<String> selectorFoto =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) subirFoto(uri);
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentPerfilBinding.inflate(inflater, container, false);
        session = new SessionManager(requireContext());
        authRepo = new AuthRepository(requireContext());
        demoRepo = new DemoRepository(requireContext());
        dashboardRepo = new DashboardRepository(requireContext());
        salasRepo = new SalaSubastaRepository(requireContext());

        com.umsa.tilcayoshop.core.ui.EdgeToEdgeHelper.applyScrollableContentInsets(
                binding.perfilScroll, 80, 108);

        if (session.esInvitado()) {
            binding.perfilContenido.setVisibility(View.GONE);
            binding.perfilInvitadoCard.setVisibility(View.VISIBLE);
            com.umsa.tilcayoshop.core.ui.SpringMotionHelper.attachPressSpring(binding.perfilIrLoginBtn);
            binding.perfilIrLoginBtn.setOnClickListener(v -> {
                session.cerrarSesion();
                startActivity(new Intent(requireContext(), LoginActivity.class));
                requireActivity().finish();
            });
            return binding.getRoot();
        }

        binding.perfilContenido.setVisibility(View.VISIBLE);
        binding.perfilInvitadoCard.setVisibility(View.GONE);
        com.umsa.tilcayoshop.core.ui.SpringMotionHelper.attachPressSpring(
                binding.perfilCambiarFotoBtn, binding.perfilGuardarBtn,
                binding.perfilSubirQrBtn, binding.perfilEditarFichaBtn,
                binding.perfilCompradorBtn, binding.perfilVendedorBtn,
                binding.perfilSubirArticuloBtn, binding.perfilIniciarLiveBtn,
                binding.perfilRevisarPagosBtn, binding.perfilDemoBtn,
                binding.perfilSalirBtn);
        cargarPerfil();
        configurarPorRol();
        cargarDashboard();
        binding.perfilCambiarFotoBtn.setOnClickListener(v -> selectorFoto.launch("image/*"));
        binding.perfilGuardarBtn.setOnClickListener(v -> guardarCambios());
        binding.perfilSubirQrBtn.setOnClickListener(v -> selectorQr.launch("image/*"));
        binding.perfilEditarFichaBtn.setOnClickListener(v -> new FichaVendedorDialog()
                .show(getChildFragmentManager(), "fichaVendedor"));
        binding.perfilCompradorBtn.setOnClickListener(v -> cambiarRol("COMPRADOR"));
        binding.perfilVendedorBtn.setOnClickListener(v -> FichaVendedorDialog.verificar(
                requireContext(), session, getChildFragmentManager(),
                () -> cambiarRol("VENDEDOR")));
        binding.perfilDemoBtn.setOnClickListener(v -> cargarDatosPrueba());
        binding.perfilSalirBtn.setOnClickListener(v -> {
            session.cerrarSesion();
            startActivity(new Intent(requireContext(), LoginActivity.class));
            requireActivity().finish();
        });
        return binding.getRoot();
    }

    private void configurarPorRol() {
        boolean vendedor = session.esVendedor() && !session.esInvitado();
        binding.perfilDashboardTitulo.setText(vendedor
                ? "🏪 Dashboard de Vendedor" : "🛍 Dashboard de Comprador");
        binding.perfilQrCard.setVisibility(vendedor ? View.VISIBLE : View.GONE);
        binding.perfilEditarFichaBtn.setVisibility(vendedor ? View.VISIBLE : View.GONE);
        if (vendedor) {
            binding.metrica1Label.setText("Ingresos confirmados");
            binding.metrica2Label.setText("Pagos por verificar");
            binding.metrica3Label.setText("Mis artículos publicados");
            binding.metrica4Label.setText("Mis salas activas");
            binding.perfilSubirArticuloBtn.setText("+ Publicar Artículo");
            binding.perfilIniciarLiveBtn.setText("📡 Mis Lives / Crear Sala");
            binding.perfilRevisarPagosBtn.setText("🧾 Revisar Ventas");
            binding.perfilSubirArticuloBtn.setOnClickListener(v -> FichaVendedorDialog.verificar(
                    requireContext(), session, getChildFragmentManager(),
                    () -> new PublicarArticuloBottomSheet()
                            .show(getChildFragmentManager(), "publicar")));
            binding.perfilIniciarLiveBtn.setOnClickListener(v -> FichaVendedorDialog.verificar(
                    requireContext(), session, getChildFragmentManager(),
                    this::mostrarIniciarLive));
            binding.perfilRevisarPagosBtn.setOnClickListener(v -> irActividad(
                    ((MainActivity) requireActivity())::irAPedidosVentas));
        } else {
            binding.metrica1Label.setText("Compras totales");
            binding.metrica2Label.setText("Por pagar / verificando");
            binding.metrica3Label.setText("Ganados en Live");
            binding.metrica4Label.setText("Total invertido");
            binding.perfilSubirArticuloBtn.setText("🛍 Explorar Catálogo");
            binding.perfilIniciarLiveBtn.setText("🔴 Ver Lives Activos");
            binding.perfilRevisarPagosBtn.setText("🧾 Mis Pedidos");
            binding.perfilSubirArticuloBtn.setOnClickListener(v -> irActividad(
                    ((MainActivity) requireActivity())::irACatalogo));
            binding.perfilIniciarLiveBtn.setOnClickListener(v -> irActividad(
                    ((MainActivity) requireActivity())::irAInicio));
            binding.perfilRevisarPagosBtn.setOnClickListener(v -> irActividad(
                    ((MainActivity) requireActivity())::irAPedidos));
        }
    }

    private void irActividad(Runnable accion) {
        accion.run();
    }

    private void cargarPerfil() {
        String id = session.getIdUsuario();
        if (id.isEmpty()) {
            Toast.makeText(requireContext(), "No se encontro tu perfil. Inicia sesion de nuevo.",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        authRepo.obtenerPerfil(id, new ApiCallback<Usuario>() {
            @Override
            public void onSuccess(Usuario usuario) {
                if (!isAdded()) return;
                if (usuario != null && !usuario.id.isEmpty()) {
                    perfil = usuario;
                    session.guardarPerfil(usuario, session.getAccessToken());
                }
                pintarPerfil();
            }

            @Override
            public void onError(String error) {
                if (!isAdded()) return;
                pintarPerfil();
                Toast.makeText(requireContext(), "No se pudo actualizar el perfil: " + error,
                        Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void pintarPerfil() {
        String nombre = perfil == null ? session.getNombre() : perfil.nombre;
        String correo = perfil == null ? session.getCorreo() : perfil.correo;
        String tiktok = perfil == null ? session.getTiktokUsername() : perfil.tiktokUsername;
        String rol = perfil == null ? session.getRolActivo() : perfil.rolActivo;
        String qr = perfil == null ? session.getQrCobroUrl() : perfil.qrCobroUrl;
        double calificacion = perfil == null
                ? session.getCalificacionPromedio() : perfil.calificacionPromedio;

        binding.perfilNombre.setText(TextUtils.isEmpty(nombre) ? "Usuario" : nombre);
        binding.perfilCorreo.setText(TextUtils.isEmpty(correo) ? "-" : correo);
        binding.perfilTiktok.setText(TextUtils.isEmpty(tiktok) ? "@sin_vincular" : "@" + tiktok);
        binding.perfilRol.setText("VENDEDOR".equalsIgnoreCase(rol) ? "VENDEDOR" : "COMPRADOR");
        binding.perfilRol.setBackgroundResource("VENDEDOR".equalsIgnoreCase(rol)
                ? R.drawable.bg_badge_magenta : R.drawable.bg_badge_cyan);
        binding.perfilRol.setTextColor(getResources().getColor("VENDEDOR".equalsIgnoreCase(rol)
                ? R.color.neon_magenta : R.color.neon_cyan));

        int estrellas = (int) Math.round(calificacion);
        StringBuilder texto = new StringBuilder();
        for (int i = 0; i < 5; i++) texto.append(i < estrellas ? "★" : "☆");
        texto.append(calificacion > 0
                ? " · " + String.format(java.util.Locale.US, "%.1f", calificacion)
                : " · Sin calificaciones");
        binding.perfilCalificacion.setText(texto.toString());

        String foto = perfil == null ? session.getFotoUrl() : perfil.fotoUrl;
        if (!TextUtils.isEmpty(foto)) {
            Glide.with(this).load(foto).circleCrop().placeholder(R.drawable.ic_logo_tilcayo)
                    .into(binding.perfilFotoPreview);
        } else {
            binding.perfilFotoPreview.setImageResource(R.drawable.ic_logo_tilcayo);
        }

        binding.perfilNombreEdit.setText(nombre);
        binding.perfilTiktokEdit.setText(tiktok);

        boolean vendedor = "VENDEDOR".equalsIgnoreCase(rol);
        int active = androidx.core.content.ContextCompat.getColor(requireContext(), R.color.accent_cyan);
        int inactive = androidx.core.content.ContextCompat.getColor(requireContext(), R.color.text_secondary);
        binding.perfilVendedorBtn.setBackgroundResource(vendedor
                ? R.drawable.bg_chip_selected : R.color.transparent);
        binding.perfilCompradorBtn.setBackgroundResource(vendedor
                ? R.color.transparent : R.drawable.bg_chip_selected);
        binding.perfilVendedorBtn.setTextColor(vendedor ? active : inactive);
        binding.perfilCompradorBtn.setTextColor(vendedor ? inactive : active);
        binding.perfilVendedorBtn.setTypeface(null,
                vendedor ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
        binding.perfilCompradorBtn.setTypeface(null,
                vendedor ? android.graphics.Typeface.NORMAL : android.graphics.Typeface.BOLD);

        binding.perfilQrEstado.setText(TextUtils.isEmpty(qr)
                ? "Aun no subiste tu QR de cobro" : "QR de cobro activo");
        if (!TextUtils.isEmpty(qr)) {
            Glide.with(this).load(qr).fitCenter()
                    .placeholder(R.drawable.ic_camera).into(binding.perfilQrPreview);
        } else {
            binding.perfilQrPreview.setImageResource(R.drawable.ic_camera);
        }
    }

    private void guardarCambios() {
        String nombre = binding.perfilNombreEdit.getText().toString().trim();
        String tiktok = AuthRepository.normalizarTikTok(
                binding.perfilTiktokEdit.getText().toString());
        if (TextUtils.isEmpty(nombre)) {
            binding.perfilNombreEdit.setError("Ingresa tu nombre");
            return;
        }
        binding.perfilGuardando.setVisibility(View.VISIBLE);
        binding.perfilGuardarBtn.setEnabled(false);
        authRepo.actualizarPerfil(session.getIdUsuario(), nombre, tiktok, null,
                new ApiCallback<Usuario>() {
                    @Override
                    public void onSuccess(Usuario usuario) {
                        if (!isAdded()) return;
                        binding.perfilGuardando.setVisibility(View.GONE);
                        binding.perfilGuardarBtn.setEnabled(true);
                        if (usuario != null) perfil = usuario;
                        session.actualizarPerfil(nombre, tiktok, session.getRolActivo());
                        if (perfil != null) {
                            perfil.nombre = nombre;
                            perfil.tiktokUsername = tiktok;
                        }
                        pintarPerfil();
                        refrescarActividad();
                        Toast.makeText(requireContext(), "Cambios guardados", Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onError(String error) {
                        if (!isAdded()) return;
                        binding.perfilGuardando.setVisibility(View.GONE);
                        binding.perfilGuardarBtn.setEnabled(true);
                        Toast.makeText(requireContext(), error, Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void subirQr(Uri uri) {
        Toast.makeText(requireContext(), "Subiendo QR de cobro...", Toast.LENGTH_SHORT).show();
        authRepo.subirQrCobro(uri, session.getIdUsuario(), new ApiCallback<String>() {
            @Override
            public void onSuccess(String url) {
                if (!isAdded()) return;
                session.actualizarQrCobro(url);
                if (perfil == null) perfil = new Usuario();
                perfil.qrCobroUrl = url;
                pintarPerfil();
                Toast.makeText(requireContext(), "QR de cobro actualizado", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onError(String error) {
                if (isAdded()) Toast.makeText(requireContext(), error, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void subirFoto(Uri uri) {
        Toast.makeText(requireContext(), "Subiendo foto...", Toast.LENGTH_SHORT).show();
        authRepo.subirFotoPerfil(uri, session.getIdUsuario(), new ApiCallback<String>() {
            @Override
            public void onSuccess(String url) {
                if (!isAdded()) return;
                session.actualizarFoto(url);
                if (perfil == null) perfil = new Usuario();
                perfil.fotoUrl = url;
                Glide.with(PerfilFragment.this).load(url).circleCrop()
                        .into(binding.perfilFotoPreview);
                refrescarActividad();
                Toast.makeText(requireContext(), "Foto actualizada", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onError(String error) {
                if (isAdded()) Toast.makeText(requireContext(), error, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void cambiarRol(String rol) {
        if (rol.equalsIgnoreCase(session.getRolActivo())) return;
        authRepo.actualizarPerfil(session.getIdUsuario(), null, null, rol,
                new ApiCallback<Usuario>() {
                    @Override
                    public void onSuccess(Usuario usuario) {
                        if (!isAdded()) return;
                        if (usuario != null) perfil = usuario;
                        session.actualizarPerfil(session.getNombre(),
                                session.getTiktokUsername(), rol);
                        if (perfil != null) perfil.rolActivo = rol;
                        pintarPerfil();
                        configurarPorRol();
                        cargarDashboard();
                        refrescarActividad();
                        Toast.makeText(requireContext(), "Modo " + rol.toLowerCase() + " activado",
                                Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onError(String error) {
                        if (isAdded()) Toast.makeText(requireContext(), error, Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void cargarDatosPrueba() {
        binding.perfilGuardando.setVisibility(View.VISIBLE);
        demoRepo.cargarDatosPrueba(session.getIdUsuario(), session.getTiktokUsername(),
                new ApiCallback<String>() {
                    @Override
                    public void onSuccess(String resultado) {
                        if (!isAdded()) return;
                        binding.perfilGuardando.setVisibility(View.GONE);
                        Toast.makeText(requireContext(), resultado, Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onError(String error) {
                        if (!isAdded()) return;
                        binding.perfilGuardando.setVisibility(View.GONE);
                        Toast.makeText(requireContext(), error, Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void cargarDashboard() {
        String id = session.getIdUsuario();
        if (id.isEmpty()) return;
        dashboardRepo.cargar(id, new ApiCallback<DashboardRepository.Metricas>() {
            @Override
            public void onSuccess(DashboardRepository.Metricas m) {
                if (!isAdded() || binding == null) return;
                if (session.esVendedor()) {
                    binding.metricaIngresos.setText("Bs " + (long) m.ingresos);
                    binding.metricaPorVerificar.setText(String.valueOf(m.porVerificar));
                    binding.metricaArticulos.setText(String.valueOf(m.articulos));
                    binding.metricaCompras.setText(String.valueOf(m.salasActivas));
                    binding.metricaPorVerificar.setTextColor(getResources().getColor(
                            m.porVerificar > 0 ? R.color.neon_magenta : R.color.text_primary));
                } else {
                    binding.metricaIngresos.setText(String.valueOf(m.comprasTotales));
                    binding.metricaPorVerificar.setText(String.valueOf(m.comprasPorPagar));
                    binding.metricaArticulos.setText(String.valueOf(m.ganadosLive));
                    binding.metricaCompras.setText("Bs " + (long) m.totalInvertido);
                    binding.metricaPorVerificar.setTextColor(getResources().getColor(
                            m.comprasPorPagar > 0 ? R.color.neon_gold : R.color.text_primary));
                }
            }

            @Override
            public void onError(String error) {
                if (isAdded()) binding.metricaIngresos.setText("Bs 0");
            }
        });
    }

    /** ModalDark Glass para crear/vincular una sala TikTok Live desde el perfil. */
    private void mostrarIniciarLive() {
        DialogCrearSalaBinding d = DialogCrearSalaBinding.inflate(LayoutInflater.from(requireContext()));
        String tiktok = session.getTiktokUsername();
        d.salaTiktokInput.setText(TextUtils.isEmpty(tiktok) ? "@" + session.getNombre() : "@" + tiktok);
        AlertDialog dialog = new AlertDialog.Builder(requireContext()).setView(d.getRoot()).create();
        com.umsa.tilcayoshop.core.ui.SpringMotionHelper.attachPressSpring(d.salaCrearConfirmBtn);
        d.salaCrearConfirmBtn.setOnClickListener(v -> {
            String user = TikTokLiveManager.normalizarUsuario(
                    d.salaTiktokInput.getText().toString());
            String titulo = d.salaTituloInput.getText().toString().trim();
            if (TextUtils.isEmpty(user)) {
                d.salaTiktokInput.setError("Ingresa tu usuario o enlace de TikTok");
                return;
            }
            if (TextUtils.isEmpty(titulo)) titulo = "Subasta Tilcayo de @" + user;
            dialog.dismiss();
            session.actualizarPerfil(session.getNombre(), user, "VENDEDOR");
            salasRepo.crearSala(session.getIdUsuario(), user, titulo,
                    new ApiCallback<SalaTransmision>() {
                        @Override
                        public void onSuccess(SalaTransmision sala) {
                            if (sala == null || !isAdded()) {
                                Toast.makeText(requireContext(), "No se pudo crear la sala",
                                        Toast.LENGTH_SHORT).show();
                                return;
                            }
                            Intent intent = new Intent(requireContext(), SalaEnVivoActivity.class);
                            intent.putExtra("salaId", sala.id);
                            intent.putExtra("salaTitulo", sala.titulo);
                            intent.putExtra("tiktokUsername", sala.tiktokUsername);
                            intent.putExtra("idVendedor", sala.idVendedor);
                            startActivity(intent);
                        }

                        @Override
                        public void onError(String error) {
                            if (isAdded()) Toast.makeText(requireContext(), error,
                                    Toast.LENGTH_SHORT).show();
                        }
                    });
        });
        dialog.show();
        GlassDialogHelper.stylizeDialogWindow(requireContext(), dialog, d.getRoot());
    }

    private void refrescarActividad() {
        if (requireActivity() instanceof MainActivity) {
            ((MainActivity) requireActivity()).refrescarEncabezado();
        }
    }
}
