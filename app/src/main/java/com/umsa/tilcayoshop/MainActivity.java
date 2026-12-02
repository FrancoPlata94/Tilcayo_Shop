package com.umsa.tilcayoshop;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.dynamicanimation.animation.SpringForce;

import com.bumptech.glide.Glide;
import com.umsa.tilcayoshop.core.config.RealtimeManager;
import com.umsa.tilcayoshop.core.config.SupabaseConfig;
import com.umsa.tilcayoshop.core.session.SessionManager;
import com.umsa.tilcayoshop.core.ui.EdgeToEdgeHelper;
import com.umsa.tilcayoshop.core.ui.GlassDialogHelper;
import com.umsa.tilcayoshop.core.ui.SpringMotionHelper;
import com.umsa.tilcayoshop.core.util.ApiCallback;
import com.umsa.tilcayoshop.data.model.Usuario;
import com.umsa.tilcayoshop.data.repository.AuthRepository;
import com.umsa.tilcayoshop.databinding.ActivityMainBinding;
import com.umsa.tilcayoshop.ui.asistente.AsistenteGatoBottomSheet;
import com.umsa.tilcayoshop.ui.auth.LoginActivity;
import com.umsa.tilcayoshop.ui.catalogo.CatalogoFragment;
import com.umsa.tilcayoshop.ui.configuracion.MenuConfiguracionBottomSheet;
import com.umsa.tilcayoshop.ui.inicio.InicioFragment;
import com.umsa.tilcayoshop.ui.pedidos.PedidosFragment;
import com.umsa.tilcayoshop.ui.perfil.PerfilFragment;
import com.umsa.tilcayoshop.ui.vendedor.FichaVendedorDialog;

/** Contenedor principal Edge-to-Edge: Capa de Contenido + Capa Funcional Liquid Glass. */
public class MainActivity extends AppCompatActivity {

    private static final String[] GATOS = {
            "¡Hola! ¿Necesitas ayuda? 🐾",
            "¿Qué se subasta hoy?",
            "Busca ropa, celulares o electrónica"
    };

    private ActivityMainBinding binding;
    private SessionManager session;
    private AuthRepository authRepo;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private int indiceGato = 0;
    private int pestañaActual = 0;
    private int navBottomInsetPx = 0;

    private final Runnable rotarGlobo = new Runnable() {
        @Override
        public void run() {
            if (binding == null) return;
            indiceGato = (indiceGato + 1) % GATOS.length;
            binding.asistenteGlobo.setText(GATOS[indiceGato]);
            handler.postDelayed(this, 6500);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdgeHelper.enable(this);
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        SupabaseConfig.init(this);
        session = new SessionManager(this);
        authRepo = new AuthRepository(this);
        if (!session.haySesion()) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        // Vincular las superficies Liquid Glass al contenedor de contenido subyacente
        binding.headerGlassBar.bindBackdropTarget(binding.fragmentContainer);
        binding.floatingNavBar.bindBackdropTarget(binding.fragmentContainer);
        binding.asistenteBubble.bindBackdropTarget(binding.fragmentContainer);

        configurarWindowInsets();
        SpringMotionHelper.attachPressSpring(
                binding.perfilRapidoBtn, binding.rolPillBtn, binding.menuBtn);

        actualizarEncabezado();
        seleccionarPestaña(0, null, false);

        binding.perfilRapidoBtn.setOnClickListener(v ->
                new MenuConfiguracionBottomSheet().show(getSupportFragmentManager(), "menu"));
        binding.menuBtn.setOnClickListener(v ->
                new MenuConfiguracionBottomSheet().show(getSupportFragmentManager(), "menu"));
        binding.rolPillBtn.setOnClickListener(v -> alternarRol());

        binding.floatingNavBar.setOnTabSelectedListener(this::seleccionarPestaña);

        configurarBurbuja();
        RealtimeManager.get().conectar();
    }

    private void configurarWindowInsets() {
        final int topBaseMargin = EdgeToEdgeHelper.dpToPx(this, 8f);
        final int bottomBaseMargin = EdgeToEdgeHelper.dpToPx(this, 12f);
        final int topScrimBase = EdgeToEdgeHelper.dpToPx(this, 88f);
        final int bottomScrimBase = EdgeToEdgeHelper.dpToPx(this, 96f);

        ViewCompat.setOnApplyWindowInsetsListener(binding.rootMain, (v, windowInsets) -> {
            Insets bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            navBottomInsetPx = bars.bottom;

            ViewGroup.MarginLayoutParams headerLp =
                    (ViewGroup.MarginLayoutParams) binding.headerGlassBar.getLayoutParams();
            headerLp.topMargin = bars.top + topBaseMargin;
            binding.headerGlassBar.setLayoutParams(headerLp);

            ViewGroup.MarginLayoutParams navLp =
                    (ViewGroup.MarginLayoutParams) binding.floatingNavBar.getLayoutParams();
            navLp.bottomMargin = bars.bottom + bottomBaseMargin;
            binding.floatingNavBar.setLayoutParams(navLp);

            ViewGroup.LayoutParams topScrimLp = binding.topScrollEdgeScrim.getLayoutParams();
            topScrimLp.height = bars.top + topScrimBase;
            binding.topScrollEdgeScrim.setLayoutParams(topScrimLp);

            ViewGroup.LayoutParams bottomScrimLp = binding.bottomScrollEdgeScrim.getLayoutParams();
            bottomScrimLp.height = bars.bottom + bottomScrimBase;
            binding.bottomScrollEdgeScrim.setLayoutParams(bottomScrimLp);

            return windowInsets;
        });
    }

    private void alternarRol() {
        if (session.esInvitado()) {
            GlassDialogHelper.verificarAccesoRegistrado(this, session, () -> { });
            return;
        }
        String nuevoRol = session.esVendedor() ? "COMPRADOR" : "VENDEDOR";
        if ("VENDEDOR".equals(nuevoRol)) {
            FichaVendedorDialog.verificar(this, session, getSupportFragmentManager(),
                    () -> cambiarRolEnServidor(nuevoRol));
            return;
        }
        cambiarRolEnServidor(nuevoRol);
    }

    private void cambiarRolEnServidor(String nuevoRol) {
        binding.rolPillBtn.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        SpringMotionHelper.pulsePop(binding.rolPillBtn);

        authRepo.actualizarPerfil(session.getIdUsuario(), null, null, nuevoRol,
                new ApiCallback<Usuario>() {
                    @Override
                    public void onSuccess(Usuario usuario) {
                        session.actualizarPerfil(session.getNombre(),
                                session.getTiktokUsername(), nuevoRol);
                        actualizarEncabezado();
                        seleccionarPestaña(pestañaActual, null, true);
                        Toast.makeText(MainActivity.this,
                                "Modo " + (session.esVendedor() ? "Vendedor" : "Comprador")
                                        + " activado", Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onError(String error) {
                        Toast.makeText(MainActivity.this, error, Toast.LENGTH_SHORT).show();
                    }
                });
    }

    /** Permite que el asistente navegue al catalogo. */
    public void irACatalogo() {
        seleccionarPestaña(1);
    }

    /** Atajo del dashboard: abre Mis Ventas directamente. */
    public void irAPedidosVentas() {
        Bundle args = new Bundle();
        args.putBoolean("modoVentas", true);
        seleccionarPestaña(2, args, true);
    }

    /** Atajo del dashboard: vuelve al inicio para crear una sala. */
    public void irAInicio() {
        seleccionarPestaña(0);
    }

    /** Atajo de comprador: abre Mis Pedidos. */
    public void irAPedidos() {
        seleccionarPestaña(2);
    }

    /** Atajo de vendedor: abre Catálogo en la vista Mis Artículos. */
    public void irACatalogoMisArticulos() {
        Bundle args = new Bundle();
        args.putBoolean("misArticulos", true);
        seleccionarPestaña(1, args, true);
    }

    /** Refresca saludo, avatar y pildora de rol tras editar el perfil. */
    public void refrescarEncabezado() {
        if (binding == null || session == null) return;
        actualizarEncabezado();
    }

    /** Recrea la pestaña Perfil para reflejar cambios de foto/datos. */
    public void refrescarPerfil() {
        actualizarEncabezado();
        if (pestañaActual == 3) seleccionarPestaña(3);
    }

    private void actualizarEncabezado() {
        boolean invitado = session.esInvitado();
        String nombre = invitado ? "Modo Invitado" : "Hola, " + session.getNombre();
        binding.saludoText.setText(nombre);
        int accentCyan = ContextCompat.getColor(this, R.color.accent_cyan);
        int secondaryColor = ContextCompat.getColor(this, R.color.text_secondary);

        if (invitado) {
            binding.headerSubtitulo.setText("Toca para iniciar sesión");
            binding.headerSubtitulo.setTextColor(secondaryColor);
            binding.rolPillBtn.setText("Comprador");
            binding.rolPillBtn.setBackgroundResource(R.drawable.bg_chip);
            binding.rolPillBtn.setTextColor(secondaryColor);
        } else {
            String tiktok = TextUtils.isEmpty(session.getTiktokUsername())
                    ? "Cuenta activa" : "@" + session.getTiktokUsername();
            binding.headerSubtitulo.setText(tiktok + " · "
                    + (session.esVendedor() ? "Vendedor" : "Comprador"));
            binding.headerSubtitulo.setTextColor(secondaryColor);

            boolean vendedor = session.esVendedor();
            binding.rolPillBtn.setText(vendedor ? "Vendedor" : "Comprador");
            binding.rolPillBtn.setBackgroundResource(vendedor
                    ? R.drawable.bg_pill_cyan : R.drawable.bg_chip);
            binding.rolPillBtn.setTextColor(vendedor
                    ? accentCyan : ContextCompat.getColor(this, R.color.text_primary));
        }

        String foto = session.getFotoUrl();
        if (!TextUtils.isEmpty(foto)) {
            Glide.with(this).load(foto).circleCrop()
                    .placeholder(R.drawable.ic_logo_tilcayo)
                    .into(binding.headerAvatarImage);
        } else {
            binding.headerAvatarImage.setImageResource(R.drawable.ic_logo_tilcayo);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        actualizarEncabezado();
    }

    private void seleccionarPestaña(int posicion) {
        seleccionarPestaña(posicion, null, true);
    }

    private void seleccionarPestaña(int posicion, @Nullable Bundle argumentos, boolean animar) {
        pestañaActual = posicion;
        binding.floatingNavBar.selectTab(posicion, animar);
        androidx.fragment.app.Fragment fragmento;
        switch (posicion) {
            case 1: fragmento = new CatalogoFragment(); break;
            case 2: fragmento = new PedidosFragment(); break;
            case 3: fragmento = new PerfilFragment(); break;
            default: fragmento = new InicioFragment(); break;
        }
        if (argumentos != null) fragmento.setArguments(argumentos);
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragmentContainer, fragmento)
                .commitAllowingStateLoss();
        if (animar) {
            SpringMotionHelper.animateEntrance(binding.fragmentContainer);
        }
    }

    private void configurarBurbuja() {
        binding.rootMain.post(() -> {
            FrameLayout.LayoutParams lp =
                    (FrameLayout.LayoutParams) binding.asistenteBubble.getLayoutParams();
            lp.setMargins(0, 0, 0, 0);
            int rightMargin = EdgeToEdgeHelper.dpToPx(this, 16f);
            int bottomOffset = navBottomInsetPx + EdgeToEdgeHelper.dpToPx(this, 96f);
            binding.asistenteBubble.setX(binding.rootMain.getWidth()
                    - binding.asistenteBubble.getWidth() - rightMargin);
            binding.asistenteBubble.setY(binding.rootMain.getHeight()
                    - binding.asistenteBubble.getHeight() - bottomOffset);
            binding.asistenteBubble.setLayoutParams(lp);
            actualizarGlobo();
            binding.asistenteGlobo.setVisibility(View.VISIBLE);
            handler.postDelayed(() -> {
                if (binding != null) {
                    binding.asistenteGlobo.animate().alpha(0f).setDuration(300L)
                            .withEndAction(() -> {
                                if (binding != null) binding.asistenteGlobo.setVisibility(View.GONE);
                            }).start();
                }
            }, 9000);
        });

        final float[] inicio = new float[2];
        final float[] rawInicio = new float[2];
        final boolean[] movido = new boolean[1];
        binding.asistenteBubble.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    inicio[0] = event.getRawX() - v.getX();
                    inicio[1] = event.getRawY() - v.getY();
                    rawInicio[0] = event.getRawX();
                    rawInicio[1] = event.getRawY();
                    movido[0] = false;
                    SpringMotionHelper.springScale(v, 0.92f,
                            SpringForce.STIFFNESS_MEDIUM, SpringForce.DAMPING_RATIO_NO_BOUNCY);
                    return true;
                case MotionEvent.ACTION_MOVE:
                    float x = event.getRawX() - inicio[0];
                    float y = event.getRawY() - inicio[1];
                    float maxX = binding.rootMain.getWidth() - v.getWidth();
                    float maxY = binding.rootMain.getHeight() - v.getHeight() - navBottomInsetPx;
                    v.setX(Math.max(0, Math.min(x, maxX)));
                    v.setY(Math.max(0, Math.min(y, maxY)));
                    if (Math.abs(event.getRawX() - rawInicio[0])
                            + Math.abs(event.getRawY() - rawInicio[1]) > 10) movido[0] = true;
                    actualizarGlobo();
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    SpringMotionHelper.springScale(v, 1.0f,
                            SpringForce.STIFFNESS_LOW, SpringForce.DAMPING_RATIO_LOW_BOUNCY);
                    if (!movido[0] && event.getActionMasked() == MotionEvent.ACTION_UP) {
                        v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                        binding.asistenteGlobo.setVisibility(View.GONE);
                        new AsistenteGatoBottomSheet().show(getSupportFragmentManager(), "gato");
                    } else {
                        // Snap elegante al borde lateral mas cercano estilo iOS AssistiveTouch
                        float snapMargin = EdgeToEdgeHelper.dpToPx(this, 14f);
                        float mid = binding.rootMain.getWidth() / 2f;
                        float targetX = (v.getX() + v.getWidth() / 2f < mid)
                                ? snapMargin
                                : (binding.rootMain.getWidth() - v.getWidth() - snapMargin);
                        v.animate().x(targetX).setDuration(200L)
                                .setUpdateListener(a -> actualizarGlobo()).start();
                    }
                    return true;
                default:
                    return true;
            }
        });
        handler.postDelayed(rotarGlobo, 6500);
    }

    private void actualizarGlobo() {
        if (binding == null) return;
        float x = binding.asistenteBubble.getX() - binding.asistenteGlobo.getWidth() - 10f;
        if (x < 12f) {
            x = binding.asistenteBubble.getX() + binding.asistenteBubble.getWidth() + 10f;
        }
        float y = binding.asistenteBubble.getY() + 10f;
        binding.asistenteGlobo.setX(Math.max(12f, x));
        binding.asistenteGlobo.setY(Math.max(12f, y));
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(rotarGlobo);
        RealtimeManager.get().desconectar();
        super.onDestroy();
    }
}
