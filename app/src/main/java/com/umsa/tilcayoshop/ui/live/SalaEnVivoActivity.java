package com.umsa.tilcayoshop.ui.live;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AlphaAnimation;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.view.animation.AnimationSet;
import android.view.animation.ScaleAnimation;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.bumptech.glide.Glide;
import com.google.gson.JsonObject;
import com.umsa.tilcayoshop.R;
import com.umsa.tilcayoshop.core.config.RealtimeManager;
import com.umsa.tilcayoshop.core.session.AppSettings;
import com.umsa.tilcayoshop.core.session.SessionManager;
import com.umsa.tilcayoshop.core.ui.AccessibilityHelper;
import com.umsa.tilcayoshop.core.ui.EdgeToEdgeHelper;
import com.umsa.tilcayoshop.core.ui.GlassDialogHelper;
import com.umsa.tilcayoshop.core.ui.SpringMotionHelper;
import com.umsa.tilcayoshop.core.util.ApiCallback;
import com.umsa.tilcayoshop.core.util.FechaUtil;
import com.umsa.tilcayoshop.data.model.Articulo;
import com.umsa.tilcayoshop.data.model.MensajeChat;
import com.umsa.tilcayoshop.data.model.Usuario;
import com.umsa.tilcayoshop.data.model.VentaArticulo;
import com.umsa.tilcayoshop.data.repository.AsistenteRepository;
import com.umsa.tilcayoshop.data.repository.AuthRepository;
import com.umsa.tilcayoshop.data.repository.ChatRepository;
import com.umsa.tilcayoshop.data.repository.SalaSubastaRepository;
import com.umsa.tilcayoshop.databinding.ActivitySalaEnVivoBinding;
import com.umsa.tilcayoshop.databinding.DialogSimularChatBinding;
import com.umsa.tilcayoshop.ui.asistente.AsistenteGatoBottomSheet;
import com.umsa.tilcayoshop.ui.pedidos.ChatPedidoBottomSheet;
import com.umsa.tilcayoshop.ui.pedidos.GanasteSubastaBottomSheet;
import com.umsa.tilcayoshop.ui.pedidos.PagoQrBottomSheet;
import com.umsa.tilcayoshop.ui.pedidos.ResumenVendedorBottomSheet;
import com.umsa.tilcayoshop.ui.vendedor.PerfilVendedorBottomSheet;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Sala de subasta/precio fijo con WebView, chat nativo y cierre profesional. */
public class SalaEnVivoActivity extends AppCompatActivity
        implements RealtimeManager.ChangeListener, TikTokLiveManager.ChatListener {

    private static final String JS_PUENTE_CHAT =
            "(function(){"
                    + "if(window.__tilcayoChatTimer)return;"
                    + "window.__tilcayoSeen=new Set();"
                    + "window.__tilcayoChatTimer=setInterval(function(){"
                    + "var nodos=document.querySelectorAll('[data-e2e=\"chat-message\"],"
                    + "[class*=\"DivChatMessage\"]');"
                    + "for(var i=0;i<nodos.length;i++){"
                    + "var n=nodos[i];var txt=(n.innerText||n.textContent||'').trim();"
                    + "if(!txt||txt.length>300||window.__tilcayoSeen.has(txt))continue;"
                    + "window.__tilcayoSeen.add(txt);"
                    + "var user='viewer';"
                    + "var u=n.querySelector('[data-e2e=\"chat-user-name\"],[class*=\"AuthorName\"]');"
                    + "if(u&&(u.innerText||u.textContent))user=(u.innerText||u.textContent).trim().replace(/^@/,'');"
                    + "if(window.AndroidTikTokBridge)window.AndroidTikTokBridge.onNuevoComentario(user,txt);"
                    + "}"
                    + "},1500);"
                    + "})();";

    private ActivitySalaEnVivoBinding binding;
    private SessionManager session;
    private AppSettings settings;
    private SalaSubastaRepository repositorio;
    private ChatRepository chatRepo;
    private TikTokLiveManager tikTok;

    private String salaId = "";
    private String tiktokUsername = "";
    private String idVendedor = "";
    private boolean esDueno = false;
    private final List<Articulo> articulos = new ArrayList<>();
    private VentaArticulo ventaActual;
    private Articulo articuloActual;
    private String ultimoIdAlerta = "";
    private String ultimoCierreId = "";
    private String ultimoPedidoId = "";
    private String ultimoQrData = "";
    private double montoAdjudicado = 0;
    private double incrementoElegido = 5;
    private double montoReservaActual = 0;
    private long cierreMilis;
    private int espectadores = 146;
    private String ultimoOrigenChat = "TIKTOK_CHAT";
    private final StringBuilder historial = new StringBuilder();
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final Runnable actualizarContador = new Runnable() {
        @Override
        public void run() {
            if (ventaActual != null) {
                long restante = cierreMilis - System.currentTimeMillis();
                if (!esDueno) {
                    binding.contadorText.setText(FechaUtil.contador(restante));
                    binding.contadorText.setTextColor(ContextCompat.getColor(
                            SalaEnVivoActivity.this,
                            restante <= 10000 ? R.color.status_danger : R.color.accent_cyan));
                }
                if (restante <= 0 && esSubastaActiva() && !ultimoCierreId.equals(ventaActual.id)) {
                    cerrarAutomaticamente();
                }
                actualizarMonitor();
            }
            espectadores = Math.max(80, espectadores + (int) (Math.random() * 5) - 2);
            binding.espectadoresText.setText("👁 " + espectadores);
            handler.postDelayed(this, 250);
        }
    };

    private final Runnable sondear = new Runnable() {
        @Override
        public void run() {
            if (ventaActual != null && !ventaActual.id.isEmpty()) refrescarVenta(false);
            else if (!salaId.isEmpty()) cargarVentasDeSala();
            handler.postDelayed(this, 1500);
        }
    };

    private final Runnable sondearChat = new Runnable() {
        @Override
        public void run() {
            cargarMensajesApp();
            handler.postDelayed(this, 2000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdgeHelper.enable(this);
        super.onCreate(savedInstanceState);
        binding = ActivitySalaEnVivoBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        configurarLiquidGlassYEdgeToEdge();

        session = new SessionManager(this);
        settings = new AppSettings(this);
        repositorio = new SalaSubastaRepository(this);
        chatRepo = new ChatRepository(this);
        salaId = getStringExtra("salaId");
        tiktokUsername = getStringExtra("tiktokUsername");
        idVendedor = getStringExtra("idVendedor");
        String titulo = getStringExtra("salaTitulo");
        binding.salaTituloText.setText(TextUtils.isEmpty(titulo) ? "Sala en vivo" : titulo);

        esDueno = !session.esInvitado() && !session.getIdUsuario().isEmpty()
                && !idVendedor.isEmpty() && idVendedor.equals(session.getIdUsuario());

        binding.volverBtn.setOnClickListener(v -> finish());
        binding.cerrarLiveBtn.setOnClickListener(v -> finish());
        binding.alertaCerrarBtn.setOnClickListener(v ->
                binding.cardAlertaDesbloqueo.setVisibility(View.GONE));
        binding.recargarLiveBtn.setOnClickListener(v -> {
            cargarWebView();
            tikTok.conectar(tiktokUsername);
            Toast.makeText(this, "Live recargado", Toast.LENGTH_SHORT).show();
        });
        binding.abrirTikTokBtn.setOnClickListener(v -> abrirEnTikTok());
        binding.simularChatBtn.setOnClickListener(v -> mostrarSimulador());
        binding.mas5Btn.setOnClickListener(v -> elegirIncremento(5));
        binding.mas10Btn.setOnClickListener(v -> elegirIncremento(10));
        binding.mas20Btn.setOnClickListener(v -> elegirIncremento(20));
        binding.pujarBtn.setOnClickListener(v -> pujarConBoton());
        binding.quieroBtn.setOnClickListener(v -> adjudicar("APP"));
        binding.desbloquearBtn.setOnClickListener(v -> desbloquear());
        binding.detenerBtn.setOnClickListener(v -> cerrarSubastaManual());
        binding.ganadorIrPagarBtn.setOnClickListener(v -> abrirPagoGanador());
        binding.pararSalaBtn.setOnClickListener(v -> pararSala());
        binding.vendedorNombreText.setOnClickListener(v ->
                PerfilVendedorBottomSheet.newInstance(idVendedor)
                        .show(getSupportFragmentManager(), "perfilVendedor"));
        binding.articulosLiveBtn.setOnClickListener(v ->
                PerfilVendedorBottomSheet.newInstance(idVendedor, true)
                        .show(getSupportFragmentManager(), "articulosLive"));
        binding.burbujaGatoSala.setOnClickListener(v ->
                new AsistenteGatoBottomSheet().show(getSupportFragmentManager(), "gato"));
        binding.chatAppEnviarBtn.setOnClickListener(v -> enviarMensajeApp());

        binding.duracion30Btn.setOnClickListener(v -> elegirDuracion(0.5, binding.duracion30Btn));
        binding.duracion1Btn.setOnClickListener(v -> elegirDuracion(1, binding.duracion1Btn));
        binding.duracion2Btn.setOnClickListener(v -> elegirDuracion(2, binding.duracion2Btn));
        binding.duracion5Btn.setOnClickListener(v -> elegirDuracion(5, binding.duracion5Btn));

        binding.modoGroup.setOnCheckedChangeListener((group, checkedId) ->
                binding.duracionChips.setVisibility(
                        checkedId == R.id.modoSubastaRadio ? View.VISIBLE : View.GONE));

        if (esDueno) {
            binding.controlesVendedor.setVisibility(View.VISIBLE);
            binding.pararSalaBtn.setVisibility(View.VISIBLE);
            binding.panelSubasta.setVisibility(View.GONE);
            binding.panelPrecioFijo.setVisibility(View.GONE);
            cargarArticulosBloqueados();
        } else {
            binding.controlesVendedor.setVisibility(View.GONE);
            binding.pararSalaBtn.setVisibility(View.GONE);
        }
        if (!salaId.isEmpty()) cargarVentasDeSala();
        cargarVendedor();

        configurarWebView();
        tikTok = new TikTokLiveManager();
        tikTok.setListener(this);
        tikTok.conectar(tiktokUsername);

        if (!AccessibilityHelper.shouldReduceMotion(this)) {
            Animation pulso = AnimationUtils.loadAnimation(this, R.anim.pulse);
            binding.liveBadge.startAnimation(pulso);
        }

        SpringMotionHelper.attachPressSpring(
                binding.volverBtn, binding.recargarLiveBtn, binding.cerrarLiveBtn,
                binding.articulosLiveBtn, binding.vendedorNombreText,
                binding.simularChatBtn, binding.abrirTikTokBtn,
                binding.pujarBtn, binding.quieroBtn, binding.desbloquearBtn,
                binding.detenerBtn, binding.pararSalaBtn, binding.ganadorIrPagarBtn,
                binding.mas5Btn, binding.mas10Btn, binding.mas20Btn,
                binding.chatAppEnviarBtn, binding.burbujaGatoSala);

        handler.post(actualizarContador);
        handler.post(sondear);
        handler.post(sondearChat);
    }

    private void configurarLiquidGlassYEdgeToEdge() {
        binding.alertaImagen.setClipToOutline(true);
        binding.articuloImagenLive.setClipToOutline(true);

        // Capa Funcional Regular: barra superior y burbuja IA desenfocan el scroll principal
        binding.salaHeaderGlass.bindBackdropTarget(binding.salaScroll);
        binding.burbujaGatoSala.bindBackdropTarget(binding.salaScroll);

        // Capa Funcional Clear: controles flotantes desenfocan el video en vivo con scrim oscuro
        binding.liveTopOverlayGlass.bindBackdropTarget(binding.webViewTikTokLive);
        binding.liveEstadoOverlayGlass.bindBackdropTarget(binding.webViewTikTokLive);
        binding.liveChatOverlayGlass.bindBackdropTarget(binding.webViewTikTokLive);

        EdgeToEdgeHelper.applyScrollableContentInsets(binding.salaScroll, 76, 96);

        final int topMarginBase = EdgeToEdgeHelper.dpToPx(this, 10f);
        final int bubbleBottomBase = EdgeToEdgeHelper.dpToPx(this, 20f);
        final int scrimBaseHeight = EdgeToEdgeHelper.dpToPx(this, 80f);
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, windowInsets) -> {
            Insets bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());

            ViewGroup.MarginLayoutParams headerLp =
                    (ViewGroup.MarginLayoutParams) binding.salaHeaderGlass.getLayoutParams();
            headerLp.topMargin = bars.top + topMarginBase;
            binding.salaHeaderGlass.setLayoutParams(headerLp);

            ViewGroup.LayoutParams scrimLp = binding.topScrollEdgeScrim.getLayoutParams();
            scrimLp.height = bars.top + scrimBaseHeight;
            binding.topScrollEdgeScrim.setLayoutParams(scrimLp);

            ViewGroup.MarginLayoutParams bubbleLp =
                    (ViewGroup.MarginLayoutParams) binding.burbujaGatoSala.getLayoutParams();
            bubbleLp.bottomMargin = bars.bottom + bubbleBottomBase;
            binding.burbujaGatoSala.setLayoutParams(bubbleLp);

            return windowInsets;
        });
    }

    private String getStringExtra(String clave) {
        String valor = getIntent().getStringExtra(clave);
        return valor == null ? "" : valor;
    }

    private boolean esSubastaActiva() {
        return ventaActual != null && ventaActual.esSubasta() && ventaActual.estaActiva();
    }

    private String urlLive() {
        return "https://www.tiktok.com/@" + TikTokLiveManager.normalizarUsuario(tiktokUsername)
                + "/live";
    }

    private void abrirEnTikTok() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(urlLive())));
        } catch (Exception e) {
            Toast.makeText(this, "No se pudo abrir TikTok", Toast.LENGTH_SHORT).show();
        }
    }

    private void cargarVendedor() {
        if (TextUtils.isEmpty(idVendedor)) return;
        new AuthRepository(this).obtenerPerfil(idVendedor, new ApiCallback<Usuario>() {
            @Override
            public void onSuccess(Usuario u) {
                if (isFinishing() || binding == null) return;
                String nombre = u == null ? "Vendedor Tilcayo" : u.nombreTiendaOCorreo();
                binding.vendedorNombreText.setText("🏪 " + nombre + " · Ver perfil →");
            }

            @Override
            public void onError(String error) {
                if (isFinishing() || binding == null) return;
                binding.vendedorNombreText.setText("🏪 " + (TextUtils.isEmpty(tiktokUsername)
                        ? "Vendedor" : "@" + tiktokUsername) + " · Ver perfil →");
            }
        });
    }

    private void pararSala() {
        if (isFinishing() || TextUtils.isEmpty(salaId)) return;
        GlassDialogHelper.confirmar(this, "Parar sala",
                "¿Finalizar esta sala y cerrar la subasta activa?", () ->
                        repositorio.finalizarSala(salaId, new ApiCallback<String>() {
                            @Override
                            public void onSuccess(String result) {
                                if (isFinishing()) return;
                                Toast.makeText(SalaEnVivoActivity.this,
                                        "Sala finalizada", Toast.LENGTH_SHORT).show();
                                finish();
                            }

                            @Override
                            public void onError(String error) {
                                if (!isFinishing()) Toast.makeText(SalaEnVivoActivity.this,
                                        error == null ? "Error" : error, Toast.LENGTH_SHORT).show();
                            }
                        }));
    }

    private void configurarWebView() {
        WebSettings settings = binding.webViewTikTokLive.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        settings.setUserAgentString(TikTokLiveManager.USER_AGENT);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        binding.webViewTikTokLive.setClipToOutline(true);
        binding.webViewTikTokLive.setBackgroundColor(Color.TRANSPARENT);
        binding.webViewTikTokLive.addJavascriptInterface(new TikTokWebBridge(), "AndroidTikTokBridge");
        binding.webViewTikTokLive.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                view.evaluateJavascript(JS_PUENTE_CHAT, null);
            }
        });
        cargarWebView();
    }

    private void cargarWebView() {
        String user = TikTokLiveManager.normalizarUsuario(tiktokUsername);
        if (!user.isEmpty()) binding.webViewTikTokLive.loadUrl(urlLive());
    }

    private class TikTokWebBridge {
        @JavascriptInterface
        public void onNuevoComentario(String usuario, String mensaje) {
            runOnUiThread(() -> {
                ultimoOrigenChat = "TIKTOK_CHAT";
                onComentario(usuario, mensaje);
            });
        }
    }

    private void elegirDuracion(double minutos, View seleccionado) {
        binding.duracionMinutosInput.setText(String.valueOf(minutos));
        int[] ids = {R.id.duracion30Btn, R.id.duracion1Btn, R.id.duracion2Btn, R.id.duracion5Btn};
        for (int id : ids) {
            View b = findViewById(id);
            if (b != null) {
                boolean activo = b == seleccionado;
                b.setBackgroundResource(activo
                        ? R.drawable.bg_chip_selected : R.drawable.bg_chip);
                if (b instanceof Button) {
                    ((Button) b).setTextColor(ContextCompat.getColor(this,
                            activo ? R.color.accent_cyan : R.color.text_primary));
                }
            }
        }
    }

    private void cargarArticulosBloqueados() {
        String id = session.getIdUsuario().isEmpty() ? idVendedor : session.getIdUsuario();
        repositorio.listarBloqueados(id, new ApiCallback<List<Articulo>>() {
            @Override
            public void onSuccess(List<Articulo> resultado) {
                articulos.clear();
                articulos.addAll(resultado);
                List<String> nombres = new ArrayList<>();
                for (Articulo a : resultado) {
                    nombres.add(a.titulo + " · Bs " + (long) a.precioBase);
                }
                ArrayAdapter<String> adaptador = new ArrayAdapter<>(SalaEnVivoActivity.this,
                        android.R.layout.simple_spinner_item, nombres);
                adaptador.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
                binding.articulosSpinner.setAdapter(adaptador);
                binding.desbloquearBtn.setEnabled(!resultado.isEmpty());
                binding.articulosSpinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
                    @Override
                    public void onItemSelected(android.widget.AdapterView<?> parent, View view,
                                               int position, long id) {
                        if (position >= 0 && position < articulos.size()) {
                            binding.reservaInput.setText(String.valueOf(articulos.get(position).montoReserva));
                        }
                    }

                    @Override
                    public void onNothingSelected(android.widget.AdapterView<?> parent) {
                    }
                });
            }

            @Override
            public void onError(String error) {
                Toast.makeText(SalaEnVivoActivity.this, error, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void cargarVentasDeSala() {
        repositorio.listarVentasDeSala(salaId, new ApiCallback<List<VentaArticulo>>() {
            @Override
            public void onSuccess(List<VentaArticulo> resultado) {
                for (VentaArticulo v : resultado) {
                    if (v.estaActiva()) {
                        aplicarVenta(v, true);
                        break;
                    }
                }
            }

            @Override
            public void onError(String error) {
            }
        });
    }

    private void desbloquear() {
        if (!esDueno) return;
        GlassDialogHelper.verificarAccesoRegistrado(this, session, () -> {
            int posicion = binding.articulosSpinner.getSelectedItemPosition();
            if (articulos.isEmpty() || posicion < 0 || posicion >= articulos.size()) {
                Toast.makeText(this, "No tienes articulos bloqueados para liberar",
                        Toast.LENGTH_SHORT).show();
                return;
            }
            Articulo articulo = articulos.get(posicion);
            boolean subasta = binding.modoSubastaRadio.isChecked();
            double precio = articulo.precioBase;
            double incremento;
            double reserva;
            long duracionSeg;
            try {
                incremento = Double.parseDouble(binding.incrementoInput.getText().toString().trim());
                reserva = Double.parseDouble(binding.reservaInput.getText().toString().trim());
                double minutos = Double.parseDouble(binding.duracionMinutosInput.getText().toString().trim());
                duracionSeg = Math.round(minutos * 60);
            } catch (NumberFormatException e) {
                incremento = 5;
                reserva = articulo.montoReserva;
                duracionSeg = 60;
            }
            if (duracionSeg < 10) duracionSeg = 10;
            if (reserva < 0) reserva = 0;
            final double reservaFinal = reserva;
            binding.salaLoading.setVisibility(View.VISIBLE);
            repositorio.liberarArticulo(salaId, articulo, subasta, precio, incremento, reservaFinal,
                    duracionSeg, new ApiCallback<VentaArticulo>() {
                        @Override
                        public void onSuccess(VentaArticulo venta) {
                            binding.salaLoading.setVisibility(View.GONE);
                            if (venta == null) {
                                Toast.makeText(SalaEnVivoActivity.this,
                                        "No se pudo liberar el articulo", Toast.LENGTH_SHORT).show();
                                return;
                            }
                            articuloActual = articulo;
                            montoReservaActual = reservaFinal;
                            ventaActual = venta;
                            aplicarVenta(venta, true);
                        }

                        @Override
                        public void onError(String error) {
                            binding.salaLoading.setVisibility(View.GONE);
                            GlassDialogHelper.mostrarMensaje(SalaEnVivoActivity.this, "Error", error);
                        }
                    });
        });
    }

    private void aplicarVenta(VentaArticulo venta, boolean nueva) {
        ventaActual = venta;
        cierreMilis = FechaUtil.aMilis(venta.cierreEn);
        if (cierreMilis <= 0) cierreMilis = System.currentTimeMillis() + 60000;
        boolean subasta = venta.esSubasta();

        binding.panelArticuloHeader.setVisibility(View.VISIBLE);
        binding.modalidadBadge.setText(subasta ? "SUBASTA EN TIEMPO REAL" : "PRECIO FIJO");
        binding.modalidadBadge.setBackgroundResource(subasta
                ? R.drawable.bg_badge_magenta : R.drawable.bg_badge_cyan);
        binding.ofertaText.setText("Bs " + (long) venta.precioActual);
        binding.liderText.setText(TextUtils.isEmpty(venta.nombreGanadorActual)
                ? "👑 Sin ofertas aún" : "👑 " + venta.nombreGanadorActual);
        if (esDueno) {
            binding.controlesVendedor.setVisibility(View.VISIBLE);
            actualizarMonitor();
        } else {
            binding.controlesVendedor.setVisibility(View.GONE);
            binding.quieroBtn.setText("¡LO QUIERO! · Bs " + (long) venta.precioActual);
        }
        aplicarEstadoResultado(venta);

        boolean debeAlertar = nueva || !ultimoIdAlerta.equals(venta.id);
        repositorio.obtenerArticulo(venta.idArticulo, new ApiCallback<Articulo>() {
            @Override
            public void onSuccess(Articulo a) {
                if (!isFinishing() && a != null) {
                    articuloActual = a;
                    montoReservaActual = a.montoReserva > 0 ? a.montoReserva : montoReservaActual;
                    pintarArticulo(a);
                }
                if (debeAlertar) mostrarAlertaDesbloqueo(a, venta);
            }

            @Override
            public void onError(String error) {
                if (debeAlertar) mostrarAlertaDesbloqueo(null, venta);
            }
        });
        if (debeAlertar) ultimoIdAlerta = venta.id;
    }

    /** Muestra controles de puja solo mientras la venta está ACTIVA. */
    private void aplicarEstadoResultado(VentaArticulo venta) {
        if (binding == null || venta == null) return;
        boolean activa = venta.estaActiva();
        boolean adjudicada = "ADJUDICADA".equalsIgnoreCase(venta.estado);
        boolean desierta = "DESIERTA".equalsIgnoreCase(venta.estado);
        boolean subasta = venta.esSubasta();

        boolean esGanador = adjudicada && !session.esInvitado()
                && !session.getIdUsuario().isEmpty()
                && session.getIdUsuario().equals(venta.idGanadorActual);

        binding.panelSubasta.setVisibility(activa && subasta && !esDueno
                ? View.VISIBLE : View.GONE);
        binding.panelPrecioFijo.setVisibility(activa && !subasta && !esDueno
                ? View.VISIBLE : View.GONE);
        binding.contadorText.setVisibility(activa && subasta && !esDueno
                ? View.VISIBLE : View.GONE);
        binding.mas5Btn.setVisibility(activa && subasta && !esDueno
                ? View.VISIBLE : View.GONE);
        binding.mas10Btn.setVisibility(activa && subasta && !esDueno
                ? View.VISIBLE : View.GONE);
        binding.mas20Btn.setVisibility(activa && subasta && !esDueno
                ? View.VISIBLE : View.GONE);
        binding.pujarBtn.setVisibility(activa && subasta && !esDueno
                ? View.VISIBLE : View.GONE);
        binding.quieroBtn.setVisibility(activa && !subasta && !esDueno
                ? View.VISIBLE : View.GONE);
        binding.pujarBtn.setEnabled(activa);
        binding.quieroBtn.setEnabled(activa);
        if (activa && subasta) binding.pujarBtn.setText("PUJAR AHORA");
        binding.detenerBtn.setVisibility(esDueno && activa ? View.VISIBLE : View.GONE);

        binding.panelGanador.setVisibility(esGanador ? View.VISIBLE : View.GONE);
        binding.panelPerdedor.setVisibility(adjudicada && !esGanador
                ? View.VISIBLE : View.GONE);
        binding.panelDesierta.setVisibility(desierta ? View.VISIBLE : View.GONE);
        if (esGanador) {
            binding.ganadorSubtitulo.setText("Adjudicado por Bs " + (long) venta.precioActual
                    + " · Ve a pagar para asegurar tu compra");
        }
        if (adjudicada && !esGanador) {
            String nombre = TextUtils.isEmpty(venta.nombreGanadorActual)
                    ? "—" : venta.nombreGanadorActual;
            binding.perdedorSubtitulo.setText("Adjudicado a " + nombre + " por Bs "
                    + (long) venta.precioActual
                    + ". Espera el siguiente artículo del vendedor.");
        }
        if (desierta) binding.desiertaText.setText("⏱ Subasta finalizada sin ofertas");

        binding.resultadoText.setVisibility(View.GONE);
    }

    private void abrirPagoGanador() {
        if (isFinishing()) return;
        GanasteSubastaBottomSheet.newInstance(
                ultimoPedidoId,
                montoAdjudicado > 0 ? montoAdjudicado
                        : (ventaActual == null ? 0 : ventaActual.precioActual),
                ultimoQrData, idVendedor,
                articuloActual == null ? "Artículo" : articuloActual.titulo,
                articuloActual == null ? "" : articuloActual.imagenUrl,
                montoReservaActual, "", "", "", "")
                .show(getSupportFragmentManager(), "ganaste");
    }

    private void pintarArticulo(Articulo a) {
        if (a == null) return;
        binding.subastaTitulo.setText(a.titulo);
        binding.fijoTitulo.setText(a.titulo + " · Bs " + (long) a.precioBase);
        if (!TextUtils.isEmpty(a.imagenUrl)) {
            Glide.with(this).load(a.imagenUrl).centerCrop().placeholder(R.drawable.ic_gift)
                    .into(binding.articuloImagenLive);
        } else {
            binding.articuloImagenLive.setImageResource(R.drawable.ic_gift);
        }
    }

    private void mostrarAlertaDesbloqueo(Articulo a, VentaArticulo venta) {
        binding.alertaTitulo.setText(a == null ? "Artículo en vivo" : a.titulo);
        binding.alertaCategoria.setText(AsistenteRepository.nombreCategoria(
                a == null ? "OTROS" : a.categoria).toUpperCase(Locale.ROOT));
        binding.alertaPrecio.setText("Bs " + (long) venta.precioActual);
        binding.alertaEstado.setText(venta.esSubasta()
                ? "¡SUBASTA EN CURSO!" : "¡COMPRA RÁPIDA ACTIVA!");
        if (a != null && !TextUtils.isEmpty(a.imagenUrl)) {
            Glide.with(this).load(a.imagenUrl).centerCrop().placeholder(R.drawable.ic_gift)
                    .into(binding.alertaImagen);
        } else {
            binding.alertaImagen.setImageResource(R.drawable.ic_gift);
        }
        binding.cardAlertaDesbloqueo.setVisibility(View.VISIBLE);
        AnimationSet set = new AnimationSet(true);
        ScaleAnimation scale = new ScaleAnimation(0.72f, 1f, 0.72f, 1f,
                Animation.RELATIVE_TO_SELF, 0.5f, Animation.RELATIVE_TO_SELF, 0.5f);
        scale.setDuration(380);
        AlphaAnimation alpha = new AlphaAnimation(0f, 1f);
        alpha.setDuration(380);
        set.addAnimation(scale);
        set.addAnimation(alpha);
        binding.cardAlertaDesbloqueo.startAnimation(set);
        if (settings.sonidoVibracionPuja()) vibrarSuave();
        handler.postDelayed(() -> {
            if (!isFinishing() && binding != null) {
                binding.cardAlertaDesbloqueo.setVisibility(View.GONE);
            }
        }, 6000);
    }

    private void vibrarSuave() {
        try {
            Vibrator vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (vibrator != null && vibrator.hasVibrator()) {
                vibrator.vibrate(VibrationEffect.createOneShot(90,
                        VibrationEffect.DEFAULT_AMPLITUDE));
            }
        } catch (Exception ignored) {
        }
    }

    private void actualizarMonitor() {
        if (!esDueno || ventaActual == null) return;
        long restante = cierreMilis - System.currentTimeMillis();
        binding.monitorVendedorText.setText("Monitor en vivo · Oferta: Bs "
                + (long) ventaActual.precioActual + " · Lider: "
                + (TextUtils.isEmpty(ventaActual.nombreGanadorActual) ? "sin ofertas"
                : ventaActual.nombreGanadorActual) + " · " + FechaUtil.contador(restante));
    }

    private void refrescarVenta(boolean mostrarError) {
        repositorio.obtenerVenta(ventaActual.id, new ApiCallback<VentaArticulo>() {
            @Override
            public void onSuccess(VentaArticulo venta) {
                if (venta == null || isFinishing()) return;
                boolean cambioEstado = !venta.estado.equalsIgnoreCase(ventaActual.estado);
                ventaActual = venta;
                cierreMilis = FechaUtil.aMilis(venta.cierreEn);
                binding.ofertaText.setText("Bs " + (long) venta.precioActual);
                binding.liderText.setText(TextUtils.isEmpty(venta.nombreGanadorActual)
                        ? "👑 Sin ofertas aún" : "👑 " + venta.nombreGanadorActual);
                actualizarMonitor();
                aplicarEstadoResultado(venta);
                if (cambioEstado && "ADJUDICADA".equalsIgnoreCase(venta.estado)) {
                    procesarAdjudicacion(venta, venta.idGanadorActual,
                            venta.nombreGanadorActual, "", "", venta.precioActual);
                }
            }

            @Override
            public void onError(String error) {
                if (mostrarError) Toast.makeText(SalaEnVivoActivity.this, error,
                        Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void cerrarAutomaticamente() {
        ultimoCierreId = ventaActual.id;
        binding.pujarBtn.setEnabled(false);
        binding.mas5Btn.setEnabled(false);
        binding.mas10Btn.setEnabled(false);
        binding.mas20Btn.setEnabled(false);
        binding.pujarBtn.setText("Subasta Finalizada");
        binding.contadorText.setText("00:00");
        cerrarSubasta();
    }

    private void cerrarSubastaManual() {
        if (ventaActual == null) return;
        GlassDialogHelper.confirmar(this, "Cerrar subasta",
                "¿Cerrar la subasta ahora y adjudicar al líder actual?", this::cerrarSubasta);
    }

    private void cerrarSubasta() {
        if (ventaActual == null) return;
        repositorio.finalizarSubasta(ventaActual.id,
                new ApiCallback<SalaSubastaRepository.ResultadoCierre>() {
                    @Override
                    public void onSuccess(SalaSubastaRepository.ResultadoCierre cierre) {
                        repositorio.obtenerVenta(ventaActual.id,
                                new ApiCallback<VentaArticulo>() {
                                    @Override
                                    public void onSuccess(VentaArticulo venta) {
                                        if (venta != null) procesarCierre(venta, cierre);
                                    }

                                    @Override
                                    public void onError(String error) {
                                        procesarCierre(ventaActual, cierre);
                                    }
                                });
                    }

                    @Override
                    public void onError(String error) {
                        ultimoCierreId = "";
                        Toast.makeText(SalaEnVivoActivity.this, error, Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void procesarCierre(VentaArticulo venta,
                                SalaSubastaRepository.ResultadoCierre cierre) {
        String idGanador = TextUtils.isEmpty(cierre.idGanador)
                ? venta.idGanadorActual : cierre.idGanador;
        String nombre = TextUtils.isEmpty(cierre.nombreGanador)
                ? venta.nombreGanadorActual : cierre.nombreGanador;
        double monto = cierre.monto > 0 ? cierre.monto : venta.precioActual;
        ultimoPedidoId = cierre.idPedido == null ? "" : cierre.idPedido;
        ultimoQrData = cierre.qrData == null ? "" : cierre.qrData;
        montoAdjudicado = monto;
        venta.idGanadorActual = idGanador;
        venta.nombreGanadorActual = nombre;
        venta.precioActual = monto;
        ventaActual = venta;
        aplicarEstadoResultado(venta);
        if ("ADJUDICADA".equalsIgnoreCase(venta.estado)) {
            procesarAdjudicacion(venta, idGanador, nombre, ultimoPedidoId, ultimoQrData, monto);
        }
    }

    private void procesarAdjudicacion(VentaArticulo venta, String idGanador,
                                      String nombreGanador, String pedidoId, String qrData) {
        procesarAdjudicacion(venta, idGanador, nombreGanador, pedidoId, qrData,
                venta.precioActual);
    }

    private void procesarAdjudicacion(VentaArticulo venta, String idGanador,
                                      String nombreGanador, String pedidoId, String qrData,
                                      double monto) {
        if (esDueno) {
            ResumenVendedorBottomSheet.newInstance(pedidoId, idGanador, nombreGanador,
                    monto > 0 ? monto : venta.precioActual)
                    .show(getSupportFragmentManager(), "resumen");
            return;
        }
        if (!session.esInvitado() && !session.getIdUsuario().isEmpty()
                && session.getIdUsuario().equals(idGanador)) {
            new AuthRepository(this).obtenerPerfil(idVendedor, new ApiCallback<Usuario>() {
                @Override
                public void onSuccess(Usuario vendedor) {
                    GanasteSubastaBottomSheet.newInstance(
                            pedidoId, monto > 0 ? monto : venta.precioActual, qrData, idVendedor,
                            articuloActual == null ? "Artículo" : articuloActual.titulo,
                            articuloActual == null ? "" : articuloActual.imagenUrl,
                            montoReservaActual,
                            vendedor == null ? "Tienda Tilcayo" : vendedor.nombreTiendaOCorreo(),
                            vendedor == null ? "" : vendedor.ciudad,
                            vendedor == null ? "" : vendedor.puntosEntrega,
                            vendedor == null ? "" : vendedor.telefonoWhatsapp)
                            .show(getSupportFragmentManager(), "ganaste");
                }

                @Override
                public void onError(String error) {
                    GanasteSubastaBottomSheet.newInstance(
                            pedidoId, monto > 0 ? monto : venta.precioActual, qrData, idVendedor,
                            articuloActual == null ? "Artículo" : articuloActual.titulo,
                            articuloActual == null ? "" : articuloActual.imagenUrl,
                            montoReservaActual, "Tienda Tilcayo", "", "", "")
                            .show(getSupportFragmentManager(), "ganaste");
                }
            });
        }
    }

    private void elegirIncremento(double valor) {
        if (esDueno || !esSubastaActiva()) return;
        incrementoElegido = valor;
        binding.ofertaText.setText("Bs " + (long) (ventaActual.precioActual + valor));
        SpringMotionHelper.pulsePop(binding.ofertaText);
        Button[] botones = {binding.mas5Btn, binding.mas10Btn, binding.mas20Btn};
        double[] valores = {5, 10, 20};
        for (int i = 0; i < botones.length; i++) {
            boolean activo = Math.abs(valores[i] - valor) < 0.01;
            botones[i].setBackgroundResource(activo
                    ? R.drawable.bg_chip_selected : R.drawable.bg_chip);
            botones[i].setTextColor(ContextCompat.getColor(this,
                    activo ? R.color.accent_cyan : R.color.text_primary));
        }
    }

    private void pujarConBoton() {
        if (esDueno || !esSubastaActiva()) return;
        GlassDialogHelper.verificarAccesoRegistrado(this, session, () ->
                pujar(ventaActual.precioActual + incrementoElegido, "APP"));
    }

    private void pujar(double monto, String origen) {
        if (esDueno || !esSubastaActiva()) return;
        String idComprador = session.getIdUsuario();
        if (TextUtils.isEmpty(idComprador)) {
            GlassDialogHelper.mostrarMensaje(this, "Acceso requerido",
                    "Inicia sesion para pujar en la subasta.");
            return;
        }
        String alias = session.getNombre().isEmpty() ? "Comprador" : session.getNombre();
        repositorio.registrarPuja(ventaActual.id, idComprador, alias, monto, origen,
                new ApiCallback<SalaSubastaRepository.ResultadoPuja>() {
                    @Override
                    public void onSuccess(SalaSubastaRepository.ResultadoPuja resultado) {
                        if (resultado == null) return;
                        if (resultado.ok) {
                            ventaActual.precioActual = resultado.precioActual;
                            if (!TextUtils.isEmpty(resultado.cierreEn)) {
                                ventaActual.cierreEn = resultado.cierreEn;
                                cierreMilis = FechaUtil.aMilis(resultado.cierreEn);
                            }
                            binding.ofertaText.setText("Bs " + (long) resultado.precioActual);
                            binding.liderText.setText("👑 " + alias);
                            actualizarMonitor();
                        }
                        if (!TextUtils.isEmpty(resultado.mensaje)) {
                            Toast.makeText(SalaEnVivoActivity.this, resultado.mensaje,
                                    Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onError(String error) {
                        Toast.makeText(SalaEnVivoActivity.this, error, Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void adjudicar(String origen) {
        if (esDueno) return;
        if (ventaActual == null || !ventaActual.estaActiva()) return;
        GlassDialogHelper.verificarAccesoRegistrado(this, session, () -> {
            String idComprador = session.getIdUsuario();
            if (TextUtils.isEmpty(idComprador)) return;
            String alias = session.getNombre().isEmpty() ? "Comprador" : session.getNombre();
            repositorio.adjudicarPrecioFijo(ventaActual.id, idComprador, alias, origen,
                    new ApiCallback<SalaSubastaRepository.ResultadoAdjudicacion>() {
                        @Override
                        public void onSuccess(SalaSubastaRepository.ResultadoAdjudicacion resultado) {
                            ultimoPedidoId = resultado.idPedido == null ? "" : resultado.idPedido;
                            ultimoQrData = resultado.qrData == null ? "" : resultado.qrData;
                            montoAdjudicado = resultado.monto;
                            if (ventaActual != null) {
                                ventaActual.estado = "ADJUDICADA";
                                ventaActual.idGanadorActual = session.getIdUsuario();
                                ventaActual.nombreGanadorActual = alias;
                                ventaActual.precioActual = resultado.monto;
                                aplicarEstadoResultado(ventaActual);
                            }
                            PagoQrBottomSheet.newInstance(resultado.idPedido, resultado.monto,
                                    resultado.qrData == null ? "" : resultado.qrData, idVendedor)
                                    .show(getSupportFragmentManager(), "pagoqr");
                        }

                        @Override
                        public void onError(String error) {
                            Toast.makeText(SalaEnVivoActivity.this, error, Toast.LENGTH_SHORT).show();
                        }
                    });
        });
    }

    private void cargarMensajesApp() {
        if (salaId.isEmpty() || isFinishing() || binding == null) return;
        chatRepo.listarSala(salaId, new ApiCallback<List<MensajeChat>>() {
            @Override
            public void onSuccess(List<MensajeChat> resultado) {
                if (isFinishing() || binding == null) return;
                StringBuilder sb = new StringBuilder();
                if (resultado != null) {
                    int inicio = Math.max(0, resultado.size() - 8);
                    for (int i = inicio; i < resultado.size(); i++) {
                        MensajeChat m = resultado.get(i);
                        if (m == null) continue;
                        if (sb.length() > 0) sb.append("\n");
                        sb.append(m.esVendedor() ? "[VENDEDOR] " : "[COMPRADOR] ")
                                .append(m.nombreMostrado()).append(": ").append(m.textoSeguro());
                    }
                }
                binding.chatAppMensajes.setText(sb.length() == 0
                        ? "Sin mensajes todavía" : sb.toString());
                binding.chatAppScroll.post(() ->
                        binding.chatAppScroll.fullScroll(View.FOCUS_DOWN));
            }

            @Override
            public void onError(String error) {
                // Se conserva el historial previo.
            }
        });
    }

    private void enviarMensajeApp() {
        String texto = binding.chatAppInput.getText().toString().trim();
        if (TextUtils.isEmpty(texto)) return;
        if (salaId.isEmpty()) {
            Toast.makeText(this, "Sala no disponible", Toast.LENGTH_SHORT).show();
            return;
        }
        binding.chatAppInput.setText("");
        String rol = session.esVendedor() ? "VENDEDOR" : "COMPRADOR";
        String alias = session.getNombre().isEmpty() ? (esDueno ? "Vendedor" : "Comprador")
                : session.getNombre();
        ultimoOrigenChat = "APP";
        chatRepo.enviarSala(salaId, session.getIdUsuario(), alias, rol, texto,
                new ApiCallback<MensajeChat>() {
                    @Override
                    public void onSuccess(MensajeChat mensaje) {
                        cargarMensajesApp();
                        if (!esDueno) procesarComentario(texto);
                    }

                    @Override
                    public void onError(String error) {
                        if (!isFinishing()) {
                            Toast.makeText(SalaEnVivoActivity.this,
                                    "No se pudo enviar el mensaje ("
                                            + (error == null ? "sin conexión" : error)
                                            + "). Intenta de nuevo.",
                                    Toast.LENGTH_SHORT).show();
                        }
                        cargarMensajesApp();
                    }
                });
    }

    private void mostrarSimulador() {
        DialogSimularChatBinding d = DialogSimularChatBinding.inflate(LayoutInflater.from(this));
        AlertDialog dialog = new AlertDialog.Builder(this).setView(d.getRoot()).create();
        d.chatYoBtn.setOnClickListener(v -> d.chatSimuladoInput.setText("yo"));
        d.chatMioBtn.setOnClickListener(v -> d.chatSimuladoInput.setText("mio"));
        d.chat180Btn.setOnClickListener(v -> d.chatSimuladoInput.setText("180"));
        SpringMotionHelper.attachPressSpring(
                d.chatYoBtn, d.chatMioBtn, d.chat180Btn, d.chatEnviarBtn);
        d.chatEnviarBtn.setOnClickListener(v -> {
            String mensaje = d.chatSimuladoInput.getText().toString().trim();
            if (mensaje.isEmpty()) return;
            ultimoOrigenChat = "SIMULADOR";
            tikTok.simular("yo", mensaje);
            dialog.dismiss();
        });
        dialog.show();
        GlassDialogHelper.stylizeDialogWindow(this, dialog, d.getRoot());
    }

    @Override
    public void onComentario(String usuario, String mensaje) {
        String nueva = "@" + usuario + ": " + mensaje;
        if (historial.length() == 0) historial.append(nueva);
        else historial.append("\n").append(nueva);
        String[] lineas = historial.toString().split("\n");
        if (lineas.length > 4) {
            historial.setLength(0);
            for (int i = lineas.length - 4; i < lineas.length; i++) {
                if (historial.length() > 0) historial.append("\n");
                historial.append(lineas[i]);
            }
        }
        binding.chatTicker.setText(historial.toString());
        procesarComentario(mensaje);
    }

    private void procesarComentario(String mensaje) {
        if (esDueno || !esSubastaActiva()) {
            if (esDueno || ventaActual == null || !ventaActual.estaActiva()) return;
        }
        String lower = mensaje.toLowerCase(Locale.ROOT);
        if (!ventaActual.esSubasta() && (lower.contains("yo") || lower.contains("mio"))) {
            adjudicar(ultimoOrigenChat);
            return;
        }
        if (ventaActual.esSubasta()) {
            Matcher m = Pattern.compile("\\d+").matcher(mensaje);
            if (m.find()) {
                try {
                    double monto = Double.parseDouble(m.group());
                    double minimo = ventaActual.precioActual + Math.max(5, ventaActual.incrementoMinimo);
                    if (monto >= minimo) pujar(monto, ultimoOrigenChat);
                } catch (NumberFormatException ignored) {
                }
            }
        }
    }

    @Override
    public void onEstado(String estado) {
        binding.estadoConexionText.setText(estado);
    }

    @Override
    public void onCambio(String tabla, String evento, JsonObject registro) {
        if (isFinishing() || binding == null) return;
        try {
            if ("ventas_articulo".equals(tabla) && registro.has("id")) {
                String id = registro.get("id").getAsString();
                if (ventaActual == null || !id.equals(ventaActual.id)) cargarVentasDeSala();
                else refrescarVenta(false);
            } else if ("pujas_compras".equals(tabla) && ventaActual != null
                    && registro.has("id_venta")
                    && ventaActual.id.equals(registro.get("id_venta").getAsString())) {
                refrescarVenta(false);
            } else if ("mensajes_sala".equals(tabla)) {
                cargarMensajesApp();
            }
        } catch (Exception ignored) {
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        RealtimeManager.get().addListener(this);
    }

    @Override
    protected void onStop() {
        RealtimeManager.get().removeListener(this);
        super.onStop();
    }

    @Override
    protected void onPause() {
        super.onPause();
        binding.webViewTikTokLive.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        binding.webViewTikTokLive.onResume();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(actualizarContador);
        handler.removeCallbacks(sondear);
        handler.removeCallbacks(sondearChat);
        if (tikTok != null) tikTok.desconectar();
        WebView web = binding.webViewTikTokLive;
        if (web != null) {
            web.stopLoading();
            web.setWebViewClient(null);
            web.removeAllViews();
            web.destroy();
        }
        super.onDestroy();
    }
}
