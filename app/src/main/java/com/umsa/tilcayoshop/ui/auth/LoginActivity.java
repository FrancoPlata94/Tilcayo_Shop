package com.umsa.tilcayoshop.ui.auth;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.api.ApiException;
import com.umsa.tilcayoshop.BuildConfig;
import com.umsa.tilcayoshop.MainActivity;
import com.umsa.tilcayoshop.R;
import com.umsa.tilcayoshop.core.session.SessionManager;
import com.umsa.tilcayoshop.core.ui.GlassDialogHelper;
import com.umsa.tilcayoshop.core.util.ApiCallback;
import com.umsa.tilcayoshop.databinding.ActivityLoginBinding;
import com.umsa.tilcayoshop.data.repository.AuthRepository;

/** Pantalla de acceso: Google, correo, TikTok y modo invitado. */
public class LoginActivity extends AppCompatActivity {

    private static final int RC_GOOGLE = 9001;

    private ActivityLoginBinding binding;
    private SessionManager session;
    private AuthRepository authRepository;
    private GoogleSignInClient googleClient;
    private boolean modoRegistro = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        com.umsa.tilcayoshop.core.ui.EdgeToEdgeHelper.enable(this);
        super.onCreate(savedInstanceState);
        binding = ActivityLoginBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        com.umsa.tilcayoshop.core.ui.EdgeToEdgeHelper.applyScrollableContentInsets(
                binding.loginScroll, 20, 24);
        com.umsa.tilcayoshop.core.ui.SpringMotionHelper.animateEntrance(binding.loginCard);
        com.umsa.tilcayoshop.core.ui.SpringMotionHelper.attachPressSpring(
                binding.googleBtn, binding.tiktokBtn, binding.tabLoginBtn,
                binding.tabRegistroBtn, binding.actionBtn, binding.guestBtn);

        session = new SessionManager(this);
        authRepository = new AuthRepository(this);
        com.umsa.tilcayoshop.core.config.SupabaseConfig.init(this);

        if (session.haySesion()) {
            irAlInicio();
            return;
        }

        GoogleSignInOptions.Builder gsoBuilder = new GoogleSignInOptions.Builder(
                GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestEmail();
        if (!TextUtils.isEmpty(BuildConfig.GOOGLE_WEB_CLIENT_ID)) {
            gsoBuilder.requestIdToken(BuildConfig.GOOGLE_WEB_CLIENT_ID);
        }
        googleClient = GoogleSignIn.getClient(this, gsoBuilder.build());

        binding.googleBtn.setOnClickListener(v -> iniciarGoogle());
        binding.tiktokBtn.setOnClickListener(v -> vincularTikTok());
        binding.tabLoginBtn.setOnClickListener(v -> cambiarModo(false));
        binding.tabRegistroBtn.setOnClickListener(v -> cambiarModo(true));
        binding.actionBtn.setOnClickListener(v -> accionCorreo());
        binding.guestBtn.setOnClickListener(v -> entrarComoInvitado());
    }

    private void cambiarModo(boolean registro) {
        modoRegistro = registro;
        binding.nombreInput.setVisibility(registro ? View.VISIBLE : View.GONE);
        if (registro) {
            com.umsa.tilcayoshop.core.ui.SpringMotionHelper.animateEntrance(binding.nombreInput);
        }
        binding.actionBtn.setText(registro ? "Crear cuenta" : "Iniciar sesión");
        binding.tabRegistroBtn.setBackgroundResource(registro
                ? R.drawable.bg_chip_selected : R.color.transparent);
        binding.tabLoginBtn.setBackgroundResource(registro
                ? R.color.transparent : R.drawable.bg_chip_selected);
        int active = androidx.core.content.ContextCompat.getColor(this, R.color.accent_cyan);
        int inactive = androidx.core.content.ContextCompat.getColor(this, R.color.text_secondary);
        binding.tabRegistroBtn.setTextColor(registro ? active : inactive);
        binding.tabLoginBtn.setTextColor(registro ? inactive : active);
        binding.tabRegistroBtn.setTypeface(null,
                registro ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
        binding.tabLoginBtn.setTypeface(null,
                registro ? android.graphics.Typeface.NORMAL : android.graphics.Typeface.BOLD);
    }

    private void iniciarGoogle() {
        if (TextUtils.isEmpty(BuildConfig.GOOGLE_WEB_CLIENT_ID)) {
            GlassDialogHelper.mostrarMensaje(this, "Configuración pendiente",
                    "Agrega GOOGLE_WEB_CLIENT_ID en local.properties y sincroniza Gradle para usar Google Sign-In.");
            return;
        }
        cargando(true);
        // Cerrar la session de Google antes de pedir el intent fuerza el
        // selector de cuenta cada vez que se pulsa "Continuar con Google".
        googleClient.signOut().addOnCompleteListener(this, task ->
                lanzarIntentGoogle());
    }

    private void lanzarIntentGoogle() {
        try {
            Intent intent = googleClient.getSignInIntent();
            startActivityForResult(intent, RC_GOOGLE);
        } catch (Exception e) {
            cargando(false);
            GlassDialogHelper.mostrarMensaje(this, "Google Sign-In",
                    "No se pudo iniciar Google Sign-In: " + e.getMessage());
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != RC_GOOGLE) return;
        cargando(false);
        try {
            GoogleSignInAccount cuenta = GoogleSignIn.getSignedInAccountFromIntent(data)
                    .getResult(ApiException.class);
            String idToken = cuenta.getIdToken();
            if (idToken == null || idToken.isEmpty()) {
                GlassDialogHelper.mostrarMensaje(this, "Google", "No se obtuvo el token de Google.");
                return;
            }
            cargando(true);
            authRepository.setTiktokPendiente(tiktokPendiente);
            authRepository.continuarConGoogle(idToken, new ApiCallback<AuthRepository.AuthResult>() {
                @Override
                public void onSuccess(AuthRepository.AuthResult result) {
                    cargando(false);
                    guardarYEntrar(result);
                }

                @Override
                public void onError(String error) {
                    cargando(false);
                    GlassDialogHelper.mostrarMensaje(LoginActivity.this, "Error de acceso", error);
                }
            });
        } catch (ApiException e) {
            if (e.getStatusCode() != 1) {
                GlassDialogHelper.mostrarMensaje(this, "Google Sign-In",
                        "No se pudo completar el acceso (codigo " + e.getStatusCode() + ").");
            }
        } catch (Exception e) {
            GlassDialogHelper.mostrarMensaje(this, "Google Sign-In", String.valueOf(e.getMessage()));
        }
    }

    private void accionCorreo() {
        String correo = binding.correoInput.getText().toString().trim();
        String password = binding.passwordInput.getText().toString();
        String nombre = binding.nombreInput.getText().toString().trim();
        if (TextUtils.isEmpty(correo) || !correo.contains("@")) {
            binding.correoInput.setError("Ingresa un correo valido");
            return;
        }
        if (password.length() < 6) {
            binding.passwordInput.setError("La contrasena debe tener al menos 6 caracteres");
            return;
        }
        if (modoRegistro && TextUtils.isEmpty(nombre)) {
            binding.nombreInput.setError("Ingresa tu nombre");
            return;
        }
        cargando(true);
        ApiCallback<AuthRepository.AuthResult> cb = new ApiCallback<AuthRepository.AuthResult>() {
            @Override
            public void onSuccess(AuthRepository.AuthResult result) {
                cargando(false);
                guardarYEntrar(result);
            }

            @Override
            public void onError(String error) {
                cargando(false);
                GlassDialogHelper.mostrarMensaje(LoginActivity.this, "Acceso", error);
            }
        };
        authRepository.setTiktokPendiente(tiktokPendiente);
        if (modoRegistro) authRepository.crearCuenta(correo, password, nombre, cb);
        else authRepository.iniciarSesion(correo, password, cb);
    }

    private void vincularTikTok() {
        String tikTok = AuthRepository.normalizarTikTok(
                binding.tiktokInput.getText().toString());
        if (TextUtils.isEmpty(tikTok)) {
            binding.tiktokInput.setError("Ingresa tu usuario de TikTok");
            return;
        }
        if (!session.haySesion() || session.esInvitado() || session.getIdUsuario().isEmpty()) {
            tiktokPendiente = tikTok;
            GlassDialogHelper.mostrarMensaje(this, "Vincular TikTok",
                    "Inicia sesion o crea una cuenta para vincular tu usuario @" + tikTok
                            + ". Luego podras usarlo en tu perfil.");
            return;
        }
        cargando(true);
        authRepository.vincularTikTok(session.getIdUsuario(), tikTok,
                new ApiCallback<com.umsa.tilcayoshop.data.model.Usuario>() {
                    @Override
                    public void onSuccess(com.umsa.tilcayoshop.data.model.Usuario usuario) {
                        cargando(false);
                        session.actualizarPerfil(session.getNombre(), tikTok, session.getRolActivo());
                        Toast.makeText(LoginActivity.this, "TikTok @" + tikTok + " vinculado",
                                Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onError(String error) {
                        cargando(false);
                        GlassDialogHelper.mostrarMensaje(LoginActivity.this, "Error", error);
                    }
                });
    }

    private String tiktokPendiente = "";

    private void guardarYEntrar(AuthRepository.AuthResult result) {
        if (result == null || result.usuario == null || result.usuario.id.isEmpty()) {
            GlassDialogHelper.mostrarMensaje(LoginActivity.this, "Acceso", "No se pudo obtener tu perfil.");
            return;
        }
        if (TextUtils.isEmpty(result.usuario.correo)) {
            result.usuario.correo = result.email == null ? "" : result.email;
        }
        if (TextUtils.isEmpty(result.usuario.nombre)) {
            String correo = result.usuario.correo;
            result.usuario.nombre = correo.contains("@") ? correo.split("@")[0] : "Usuario";
        }
        if (TextUtils.isEmpty(result.usuario.tiktokUsername)
                && !TextUtils.isEmpty(tiktokPendiente)) {
            result.usuario.tiktokUsername = tiktokPendiente;
        }
        // El perfil ya trae el UUID real, el rol, el QR y la calificacion leidos
        // de public.usuarios (o recien creados con el UUID de Supabase Auth).
        session.guardarPerfil(result.usuario, result.token);
        session.guardarTokens(result.token, result.refreshToken);
        tiktokPendiente = "";
        irAlInicio();
    }

    private void entrarComoInvitado() {
        session.guardarInvitado();
        irAlInicio();
    }

    private void irAlInicio() {
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }

    private void cargando(boolean activo) {
        binding.loadingProgress.setVisibility(activo ? View.VISIBLE : View.GONE);
        binding.googleBtn.setEnabled(!activo);
        binding.actionBtn.setEnabled(!activo);
        binding.guestBtn.setEnabled(!activo);
    }
}
