package com.umsa.tilcayoshop.ui.configuracion;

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
import androidx.core.content.ContextCompat;

import com.bumptech.glide.Glide;
import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.umsa.tilcayoshop.BuildConfig;
import com.umsa.tilcayoshop.MainActivity;
import com.umsa.tilcayoshop.R;
import com.umsa.tilcayoshop.core.session.AppSettings;
import com.umsa.tilcayoshop.core.session.SessionManager;
import com.umsa.tilcayoshop.core.ui.GlassDialogHelper;
import com.umsa.tilcayoshop.core.ui.GlassSheetHelper;
import com.umsa.tilcayoshop.core.ui.SpringMotionHelper;
import com.umsa.tilcayoshop.core.util.ApiCallback;
import com.umsa.tilcayoshop.data.model.SalaTransmision;
import com.umsa.tilcayoshop.data.model.Usuario;
import com.umsa.tilcayoshop.data.repository.AuthRepository;
import com.umsa.tilcayoshop.data.repository.DashboardRepository;
import com.umsa.tilcayoshop.data.repository.DemoRepository;
import com.umsa.tilcayoshop.data.repository.SalaSubastaRepository;
import com.umsa.tilcayoshop.databinding.DialogCrearSalaBinding;
import com.umsa.tilcayoshop.databinding.DialogEditarDatosBinding;
import com.umsa.tilcayoshop.databinding.DialogInfoAppBinding;
import com.umsa.tilcayoshop.databinding.SheetMenuConfiguracionBinding;
import com.umsa.tilcayoshop.ui.auth.LoginActivity;
import com.umsa.tilcayoshop.ui.catalogo.PublicarArticuloBottomSheet;
import com.umsa.tilcayoshop.ui.live.SalaEnVivoActivity;
import com.umsa.tilcayoshop.ui.live.TikTokLiveManager;
import com.umsa.tilcayoshop.ui.vendedor.FichaVendedorDialog;

/** Panel profesional de perfil, dashboard, ajustes y sesion. */
public class MenuConfiguracionBottomSheet extends BottomSheetDialogFragment {

    private SheetMenuConfiguracionBinding binding;
    private SessionManager session;
    private AuthRepository authRepo;
    private DashboardRepository dashboardRepo;
    private DemoRepository demoRepo;
    private SalaSubastaRepository salasRepo;
    private AppSettings settings;
    private DialogEditarDatosBinding editarBinding;
    private boolean inicializando = true;

    private final ActivityResultLauncher<String> selectorFoto =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) subirFoto(uri);
            });

    private final ActivityResultLauncher<String> selectorQr =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null && isAdded()) subirQr(uri);
            });

    @Nullable
    @Override
    public View onCreateView(LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = SheetMenuConfiguracionBinding.inflate(inflater, container, false);
        session = new SessionManager(requireContext());
        authRepo = new AuthRepository(requireContext());
        dashboardRepo = new DashboardRepository(requireContext());
        demoRepo = new DemoRepository(requireContext());
        salasRepo = new SalaSubastaRepository(requireContext());
        settings = new AppSettings(requireContext());

        pintarCabecera();
        configurarApariencia();

        if (session.esInvitado()) {
            binding.menuContenido.setVisibility(View.GONE);
            binding.menuInvitadoCard.setVisibility(View.VISIBLE);
            binding.menuIrLoginBtn.setOnClickListener(v -> irAlLogin());
            SpringMotionHelper.attachPressSpring(binding.menuIrLoginBtn);
            return binding.getRoot();
        }

        binding.menuContenido.setVisibility(View.VISIBLE);
        binding.menuInvitadoCard.setVisibility(View.GONE);
        cargarDashboard();

        binding.menuCambiarFotoBtn.setOnClickListener(v -> selectorFoto.launch("image/*"));
        configurarPorRol();
        binding.menuDemoBtn.setOnClickListener(v ->
                demoRepo.cargarDatosPrueba(session.getIdUsuario(), session.getTiktokUsername(),
                        new ApiCallback<String>() {
                            @Override
                            public void onSuccess(String result) {
                                if (isAdded()) Toast.makeText(requireContext(), result,
                                        Toast.LENGTH_SHORT).show();
                            }

                            @Override
                            public void onError(String error) {
                                if (isAdded()) Toast.makeText(requireContext(), error,
                                        Toast.LENGTH_SHORT).show();
                            }
                        }));

        binding.menuSwitchAlertas.setChecked(settings.alertasSubastaLive());
        binding.menuSwitchSonido.setChecked(settings.sonidoVibracionPuja());
        binding.menuSwitchAlertas.setOnCheckedChangeListener((b, checked) ->
                settings.setAlertasSubastaLive(checked));
        binding.menuSwitchSonido.setOnCheckedChangeListener((b, checked) ->
                settings.setSonidoVibracionPuja(checked));

        binding.menuInfoBtn.setOnClickListener(v -> mostrarInfoApp());
        binding.menuCambiarCuentaBtn.setOnClickListener(v -> cambiarDeCuenta(true));
        binding.menuCerrarSesionBtn.setOnClickListener(v -> cambiarDeCuenta(false));
        SpringMotionHelper.attachPressSpring(
                binding.menuCambiarFotoBtn, binding.menuEditarDatosBtn,
                binding.menuGuardarDatosBtn, binding.menuEditarFichaBtn,
                binding.menuPublicarBtn, binding.menuIniciarLiveBtn,
                binding.menuRevisarPagosBtn, binding.menuMisArticulosBtn,
                binding.menuDemoBtn, binding.menuInfoBtn,
                binding.menuCambiarCuentaBtn, binding.menuCerrarSesionBtn);
        inicializando = false;
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        GlassSheetHelper.apply(this, view);
    }

    private void configurarApariencia() {
        actualizarSegmentoTema(settings.getModoTema());
        binding.temaOscuroBtn.setOnClickListener(v -> aplicarModoTema(AppSettings.TEMA_OSCURO));
        binding.temaClaroBtn.setOnClickListener(v -> aplicarModoTema(AppSettings.TEMA_CLARO));
        binding.temaSistemaBtn.setOnClickListener(v -> aplicarModoTema(AppSettings.TEMA_SISTEMA));

        binding.menuSwitchTransparencia.setChecked(settings.reducirTransparencia());
        binding.menuSwitchTransparencia.setOnCheckedChangeListener((btn, checked) -> {
            settings.setReducirTransparencia(checked);
            if (getActivity() != null) {
                getActivity().recreate();
            }
            dismiss();
        });
        SpringMotionHelper.attachPressSpring(
                binding.temaOscuroBtn, binding.temaClaroBtn, binding.temaSistemaBtn);
    }

    private void aplicarModoTema(int modo) {
        if (settings.getModoTema() == modo) return;
        actualizarSegmentoTema(modo);
        settings.setModoTema(modo);
        dismiss();
    }

    private void actualizarSegmentoTema(int modo) {
        int activeColor = ContextCompat.getColor(requireContext(), R.color.accent_cyan);
        int inactiveColor = ContextCompat.getColor(requireContext(), R.color.text_secondary);

        boolean oscuro = modo == AppSettings.TEMA_OSCURO;
        boolean claro = modo == AppSettings.TEMA_CLARO;
        boolean sistema = modo == AppSettings.TEMA_SISTEMA;

        binding.temaOscuroBtn.setBackgroundResource(
                oscuro ? R.drawable.bg_chip_selected : android.R.color.transparent);
        binding.temaOscuroBtn.setTextColor(oscuro ? activeColor : inactiveColor);

        binding.temaClaroBtn.setBackgroundResource(
                claro ? R.drawable.bg_chip_selected : android.R.color.transparent);
        binding.temaClaroBtn.setTextColor(claro ? activeColor : inactiveColor);

        binding.temaSistemaBtn.setBackgroundResource(
                sistema ? R.drawable.bg_chip_selected : android.R.color.transparent);
        binding.temaSistemaBtn.setTextColor(sistema ? activeColor : inactiveColor);
    }

    private void configurarPorRol() {
        boolean vendedor = session.esVendedor() && !session.esInvitado();
        binding.menuEditarFichaBtn.setVisibility(vendedor ? View.VISIBLE : View.GONE);
        binding.menuGuardarDatosBtn.setVisibility(View.VISIBLE);
        binding.menuGuardarDatosBtn.setOnClickListener(v -> mostrarEditarDatos(vendedor));
        binding.menuDashboardTitulo.setText(vendedor
                ? "🏪 Dashboard de Vendedor" : "🛍 Dashboard de Comprador");
        if (vendedor) {
            binding.menuMetrica1Label.setText("Ingresos confirmados");
            binding.menuMetrica2Label.setText("Por verificar");
            binding.menuMetrica3Label.setText("Mis artículos");
            binding.menuMetrica4Label.setText("Mis salas activas");
            binding.menuPublicarBtn.setText("+ Publicar Artículo");
            binding.menuIniciarLiveBtn.setText("📡 Mis Lives / Crear Sala");
            binding.menuRevisarPagosBtn.setText("🧾 Revisar Ventas");
            binding.menuMisArticulosBtn.setVisibility(View.VISIBLE);
            binding.menuEditarDatosBtn.setOnClickListener(v -> mostrarEditarDatos(true));
            binding.menuEditarFichaBtn.setOnClickListener(v -> new FichaVendedorDialog()
                    .show(requireActivity().getSupportFragmentManager(), "fichaVendedor"));
            binding.menuPublicarBtn.setOnClickListener(v -> FichaVendedorDialog.verificar(
                    requireContext(), session, requireActivity().getSupportFragmentManager(), () -> {
                        dismiss();
                        new PublicarArticuloBottomSheet()
                                .show(requireActivity().getSupportFragmentManager(), "publicar");
                    }));
            binding.menuIniciarLiveBtn.setOnClickListener(v -> FichaVendedorDialog.verificar(
                    requireContext(), session, requireActivity().getSupportFragmentManager(),
                    this::mostrarIniciarLive));
            binding.menuRevisarPagosBtn.setOnClickListener(v -> irActividad(
                    ((MainActivity) requireActivity())::irAPedidosVentas));
            binding.menuMisArticulosBtn.setOnClickListener(v -> irActividad(
                    ((MainActivity) requireActivity())::irACatalogoMisArticulos));
        } else {
            binding.menuMetrica1Label.setText("Compras totales");
            binding.menuMetrica2Label.setText("Por pagar / verificando");
            binding.menuMetrica3Label.setText("Ganados en Live");
            binding.menuMetrica4Label.setText("Total invertido");
            binding.menuPublicarBtn.setText("🛍 Explorar Catálogo");
            binding.menuIniciarLiveBtn.setText("🔴 Ver Lives Activos");
            binding.menuRevisarPagosBtn.setText("🧾 Mis Pedidos");
            binding.menuMisArticulosBtn.setVisibility(View.GONE);
            binding.menuEditarDatosBtn.setOnClickListener(v -> mostrarEditarDatos(false));
            binding.menuPublicarBtn.setOnClickListener(v -> irActividad(
                    ((MainActivity) requireActivity())::irACatalogo));
            binding.menuIniciarLiveBtn.setOnClickListener(v -> irActividad(
                    ((MainActivity) requireActivity())::irAInicio));
            binding.menuRevisarPagosBtn.setOnClickListener(v -> irActividad(
                    ((MainActivity) requireActivity())::irAPedidos));
        }
    }

    private void irActividad(Runnable accion) {
        dismiss();
        accion.run();
    }

    private void pintarCabecera() {
        boolean invitado = session.esInvitado();
        binding.menuNombreText.setText(invitado ? "Modo Invitado" : session.getNombre());
        binding.menuSubtituloText.setText(invitado ? "Toca para iniciar sesión"
                : "@" + (TextUtils.isEmpty(session.getTiktokUsername())
                ? "sin_tiktok" : session.getTiktokUsername())
                + " · " + (session.esVendedor() ? "Vendedor" : "Comprador"));
        String foto = session.getFotoUrl();
        if (!TextUtils.isEmpty(foto)) {
            Glide.with(this).load(foto).circleCrop().placeholder(R.drawable.ic_logo_tilcayo)
                    .into(binding.menuAvatarImage);
        }
    }

    private void cargarDashboard() {
        String id = session.getIdUsuario();
        if (id.isEmpty()) return;
        dashboardRepo.cargar(id, new ApiCallback<DashboardRepository.Metricas>() {
            @Override
            public void onSuccess(DashboardRepository.Metricas m) {
                if (!isAdded() || binding == null) return;
                if (session.esVendedor()) {
                    binding.menuIngresos.setText("Bs " + (long) m.ingresos);
                    binding.menuPorVerificar.setText(String.valueOf(m.porVerificar));
                    binding.menuArticulos.setText(String.valueOf(m.articulos));
                    binding.menuCompras.setText(String.valueOf(m.salasActivas));
                    binding.menuPorVerificar.setTextColor(getResources().getColor(
                            m.porVerificar > 0 ? R.color.neon_magenta : R.color.text_primary));
                } else {
                    binding.menuIngresos.setText(String.valueOf(m.comprasTotales));
                    binding.menuPorVerificar.setText(String.valueOf(m.comprasPorPagar));
                    binding.menuArticulos.setText(String.valueOf(m.ganadosLive));
                    binding.menuCompras.setText("Bs " + (long) m.totalInvertido);
                    binding.menuPorVerificar.setTextColor(getResources().getColor(
                            m.comprasPorPagar > 0 ? R.color.neon_gold : R.color.text_primary));
                }
            }

            @Override
            public void onError(String error) {
                // Se conservan los valores por defecto.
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
                Glide.with(MenuConfiguracionBottomSheet.this).load(url).circleCrop()
                        .into(binding.menuAvatarImage);
                refrescarActividad();
                Toast.makeText(requireContext(), "Foto actualizada", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onError(String error) {
                if (isAdded()) Toast.makeText(requireContext(), error, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void subirQr(Uri uri) {
        authRepo.subirQrCobro(uri, session.getIdUsuario(), new ApiCallback<String>() {
            @Override
            public void onSuccess(String url) {
                session.actualizarQrCobro(url);
                if (editarBinding != null && editarBinding.getRoot().getParent() != null) {
                    Glide.with(MenuConfiguracionBottomSheet.this).load(url).fitCenter()
                            .placeholder(R.drawable.ic_camera)
                            .into(editarBinding.editarQrPreview);
                }
                Toast.makeText(requireContext(), "QR de cobro actualizado", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onError(String error) {
                if (isAdded()) Toast.makeText(requireContext(), error, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void mostrarEditarDatos(boolean vendedor) {
        editarBinding = DialogEditarDatosBinding.inflate(LayoutInflater.from(requireContext()));
        editarBinding.editarQrPreview.setVisibility(vendedor ? View.VISIBLE : View.GONE);
        editarBinding.editarQrBtn.setVisibility(vendedor ? View.VISIBLE : View.GONE);
        editarBinding.editarNombreInput.setText(session.getNombre());
        editarBinding.editarTiktokInput.setText(session.getTiktokUsername());
        if (!TextUtils.isEmpty(session.getQrCobroUrl())) {
            Glide.with(this).load(session.getQrCobroUrl()).fitCenter()
                    .placeholder(R.drawable.ic_camera).into(editarBinding.editarQrPreview);
        }
        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setView(editarBinding.getRoot()).create();
        editarBinding.editarQrBtn.setOnClickListener(v -> selectorQr.launch("image/*"));
        SpringMotionHelper.attachPressSpring(editarBinding.editarQrBtn, editarBinding.editarGuardarBtn);
        editarBinding.editarGuardarBtn.setOnClickListener(v -> {
            String nombre = editarBinding.editarNombreInput.getText().toString().trim();
            String tiktok = AuthRepository.normalizarTikTok(
                    editarBinding.editarTiktokInput.getText().toString());
            if (TextUtils.isEmpty(nombre)) {
                editarBinding.editarNombreInput.setError("Ingresa tu nombre");
                return;
            }
            authRepo.actualizarPerfil(session.getIdUsuario(), nombre, tiktok, null,
                    new ApiCallback<Usuario>() {
                        @Override
                        public void onSuccess(Usuario usuario) {
                            if (!isAdded()) return;
                            session.actualizarPerfil(nombre, tiktok, session.getRolActivo());
                            pintarCabecera();
                            refrescarActividad();
                            dialog.dismiss();
                            Toast.makeText(requireContext(), "Datos guardados", Toast.LENGTH_SHORT).show();
                        }

                        @Override
                        public void onError(String error) {
                            if (isAdded()) Toast.makeText(requireContext(), error,
                                    Toast.LENGTH_SHORT).show();
                        }
                    });
        });
        dialog.show();
        GlassDialogHelper.stylizeDialogWindow(requireContext(), dialog, editarBinding.getRoot());
    }

    private void mostrarIniciarLive() {
        DialogCrearSalaBinding d = DialogCrearSalaBinding.inflate(LayoutInflater.from(requireContext()));
        String tiktok = session.getTiktokUsername();
        d.salaTiktokInput.setText(TextUtils.isEmpty(tiktok) ? "@" + session.getNombre() : "@" + tiktok);
        AlertDialog dialog = new AlertDialog.Builder(requireContext()).setView(d.getRoot()).create();
        SpringMotionHelper.attachPressSpring(d.salaCrearConfirmBtn);
        d.salaCrearConfirmBtn.setOnClickListener(v -> {
            String user = TikTokLiveManager.normalizarUsuario(d.salaTiktokInput.getText().toString());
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
                            if (sala == null || !isAdded()) return;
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

    private void mostrarInfoApp() {
        DialogInfoAppBinding d = DialogInfoAppBinding.inflate(LayoutInflater.from(requireContext()));
        AlertDialog dialog = new AlertDialog.Builder(requireContext()).setView(d.getRoot()).create();
        SpringMotionHelper.attachPressSpring(d.infoCerrarBtn);
        d.infoCerrarBtn.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
        GlassDialogHelper.stylizeDialogWindow(requireContext(), dialog, d.getRoot());
    }

    private void cambiarDeCuenta(boolean cerrarGoogle) {
        Runnable salir = () -> {
            session.cerrarSesion();
            Intent intent = new Intent(requireContext(), LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            requireActivity().finish();
        };
        if (cerrarGoogle && !TextUtils.isEmpty(BuildConfig.GOOGLE_WEB_CLIENT_ID)) {
            GoogleSignInOptions gso = new GoogleSignInOptions.Builder(
                    GoogleSignInOptions.DEFAULT_SIGN_IN)
                    .requestIdToken(BuildConfig.GOOGLE_WEB_CLIENT_ID)
                    .requestEmail().build();
            GoogleSignInClient client = GoogleSignIn.getClient(requireActivity(), gso);
            client.signOut().addOnCompleteListener(requireActivity(), task -> salir.run());
        } else {
            salir.run();
        }
    }

    private void irAlLogin() {
        cambiarDeCuenta(false);
    }

    private void refrescarActividad() {
        if (requireActivity() instanceof MainActivity) {
            ((MainActivity) requireActivity()).refrescarPerfil();
        }
    }
}
