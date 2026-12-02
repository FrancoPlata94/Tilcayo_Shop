package com.umsa.tilcayoshop.ui.vendedor;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import com.bumptech.glide.Glide;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

import com.umsa.tilcayoshop.R;
import com.umsa.tilcayoshop.core.session.SessionManager;
import com.umsa.tilcayoshop.core.ui.GlassDialogHelper;
import com.umsa.tilcayoshop.core.ui.GlassSheetHelper;
import com.umsa.tilcayoshop.core.ui.SpringMotionHelper;
import com.umsa.tilcayoshop.core.util.ApiCallback;
import com.umsa.tilcayoshop.data.model.Articulo;
import com.umsa.tilcayoshop.data.model.Usuario;
import com.umsa.tilcayoshop.data.repository.ArticuloRepository;
import com.umsa.tilcayoshop.data.repository.AuthRepository;
import com.umsa.tilcayoshop.databinding.SheetPerfilVendedorBinding;
import com.umsa.tilcayoshop.ui.catalogo.DetalleArticuloBottomSheet;

import java.util.List;

/** Perfil público del vendedor con valoración y vitrina separada por estado. */
public class PerfilVendedorBottomSheet extends BottomSheetDialogFragment {

    private SheetPerfilVendedorBinding binding;
    private SessionManager session;
    private AuthRepository authRepo;
    private ArticuloRepository articulosRepo;
    private String idVendedor = "";
    private boolean soloLive = false;
    private int puntaje = 0;

    public static PerfilVendedorBottomSheet newInstance(String idVendedor) {
        return newInstance(idVendedor, false);
    }

    public static PerfilVendedorBottomSheet newInstance(String idVendedor, boolean soloLive) {
        PerfilVendedorBottomSheet sheet = new PerfilVendedorBottomSheet();
        Bundle args = new Bundle();
        args.putString("idVendedor", idVendedor == null ? "" : idVendedor);
        args.putBoolean("soloLive", soloLive);
        sheet.setArguments(args);
        return sheet;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Bundle args = getArguments();
        if (args != null) {
            idVendedor = args.getString("idVendedor", "");
            soloLive = args.getBoolean("soloLive", false);
        }
        session = new SessionManager(requireContext());
        authRepo = new AuthRepository(requireContext());
        articulosRepo = new ArticuloRepository(requireContext());
    }

    @Nullable
    @Override
    public View onCreateView(LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = SheetPerfilVendedorBinding.inflate(inflater, container, false);

        TextView[] estrellas = {binding.pvStar1, binding.pvStar2, binding.pvStar3,
                binding.pvStar4, binding.pvStar5};
        for (int i = 0; i < estrellas.length; i++) {
            final int valor = i + 1;
            estrellas[i].setOnClickListener(v -> {
                puntaje = valor;
                pintarEstrellas(estrellas, valor);
            });
        }
        binding.pvEnviarCalificacionBtn.setOnClickListener(v -> enviarCalificacion());
        binding.pvCerrarBtn.setOnClickListener(v -> dismiss());
        SpringMotionHelper.attachPressSpring(binding.pvEnviarCalificacionBtn, binding.pvCerrarBtn);

        if (soloLive) {
            binding.pvTiendaTitulo.setVisibility(View.GONE);
            binding.pvTiendaList.setVisibility(View.GONE);
        }
        cargarVendedor();
        cargarArticulos();
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        GlassSheetHelper.apply(this, view);
    }

    private void pintarEstrellas(TextView[] estrellas, int valor) {
        for (int i = 0; i < estrellas.length; i++) {
            estrellas[i].setText(i < valor ? "★" : "☆");
        }
    }

    private void cargarVendedor() {
        if (idVendedor.isEmpty()) return;
        authRepo.obtenerPerfil(idVendedor, new ApiCallback<Usuario>() {
            @Override
            public void onSuccess(Usuario u) {
                if (binding == null || !isAdded() || u == null) return;
                binding.pvTienda.setText(u.nombreTiendaOCorreo());
                binding.pvNombre.setText(TextUtils.isEmpty(u.nombre)
                        ? "Vendedor Tilcayo" : u.nombre);
                binding.pvTiktok.setText(TextUtils.isEmpty(u.tiktokUsername)
                        ? "@sin_tiktok" : "@" + u.tiktokUsername);
                binding.pvCiudad.setText(TextUtils.isEmpty(u.ciudad)
                        ? "Ciudad no registrada" : "📍 " + u.ciudad + " · " + u.ubicacionTienda);
                binding.pvPuntos.setText(TextUtils.isEmpty(u.puntosEntrega)
                        ? "Entregas a coordinar" : "Entregas: " + u.puntosEntrega);
                binding.pvRating.setText(estrellas((int) Math.round(u.calificacionPromedio))
                        + " · " + String.format(java.util.Locale.US, "%.1f", u.calificacionPromedio));
                if (!TextUtils.isEmpty(u.fotoUrl)) {
                    Glide.with(PerfilVendedorBottomSheet.this).load(u.fotoUrl).circleCrop()
                            .placeholder(R.drawable.ic_logo_tilcayo).into(binding.pvAvatar);
                }
            }

            @Override
            public void onError(String error) {
                // Se conserva la cabecera por defecto.
            }
        });
    }

    private void cargarArticulos() {
        if (idVendedor.isEmpty()) return;
        articulosRepo.listarPorVendedor(idVendedor, new ApiCallback<List<Articulo>>() {
            @Override
            public void onSuccess(List<Articulo> resultado) {
                if (binding == null || !isAdded()) return;
                binding.pvLiveList.removeAllViews();
                binding.pvTiendaList.removeAllViews();
                int live = 0;
                int tienda = 0;
                if (resultado != null) {
                    for (Articulo a : resultado) {
                        if (a == null) continue;
                        boolean exclusivo = a.estaBloqueado()
                                || "EN_VIVO".equalsIgnoreCase(a.estadoVitrina);
                        if (exclusivo) {
                            binding.pvLiveList.addView(fila(a, true));
                            live++;
                        } else if (a.esDisponible()) {
                            binding.pvTiendaList.addView(fila(a, false));
                            tienda++;
                        }
                    }
                }
                if (live == 0) {
                    binding.pvLiveList.addView(texto("Sin artículos exclusivos por ahora"));
                }
                if (!soloLive && tienda == 0) {
                    binding.pvTiendaList.addView(texto("Sin artículos disponibles en tienda"));
                }
            }

            @Override
            public void onError(String error) {
                if (binding != null && isAdded()) {
                    binding.pvLiveList.addView(texto("No se pudo cargar la vitrina"));
                }
            }
        });
    }

    private View fila(Articulo a, boolean exclusivo) {
        LinearLayout row = new LinearLayout(requireContext());
        row.setOrientation(LinearLayout.VERTICAL);
        row.setBackgroundResource(R.drawable.bg_glass_card);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = 10;
        row.setLayoutParams(lp);
        row.setPadding(16, 14, 16, 14);

        TextView titulo = new TextView(requireContext());
        titulo.setText((exclusivo ? "🔒 " : "🛍 ") + (TextUtils.isEmpty(a.titulo)
                ? "Artículo" : a.titulo) + " · Bs " + (long) a.precioBase);
        titulo.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_primary));
        titulo.setTextSize(14f);
        titulo.setTypeface(null, android.graphics.Typeface.BOLD);
        row.addView(titulo);

        TextView categoria = new TextView(requireContext());
        categoria.setText(exclusivo ? "Exclusivo Live" : "Disponible en tienda");
        categoria.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary));
        categoria.setTextSize(12f);
        row.addView(categoria);

        if (!exclusivo) {
            TextView ver = new TextView(requireContext());
            ver.setText("Ver detalle →");
            ver.setTextColor(ContextCompat.getColor(requireContext(), R.color.accent_cyan));
            ver.setTextSize(12f);
            ver.setTypeface(null, android.graphics.Typeface.BOLD);
            ver.setPadding(0, 8, 0, 0);
            ver.setOnClickListener(v -> DetalleArticuloBottomSheet.newInstance(a)
                    .show(getChildFragmentManager(), "detalle"));
            row.addView(ver);
        }
        return row;
    }

    private View texto(String mensaje) {
        TextView tv = new TextView(requireContext());
        tv.setText(mensaje);
        tv.setTextColor(getResources().getColor(R.color.text_secondary));
        tv.setTextSize(12f);
        tv.setPadding(4, 6, 4, 6);
        return tv;
    }

    private void enviarCalificacion() {
        if (session.esInvitado() || session.getIdUsuario().isEmpty()) {
            GlassDialogHelper.verificarAccesoRegistrado(requireContext(), session, () -> { });
            return;
        }
        if (puntaje < 1) {
            Toast.makeText(requireContext(), "Selecciona de 1 a 5 estrellas",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        binding.pvEnviarCalificacionBtn.setEnabled(false);
        String comentario = binding.pvComentarioInput.getText().toString().trim();
        authRepo.calificarVendedor(idVendedor, session.getIdUsuario(), puntaje, comentario,
                new ApiCallback<Boolean>() {
                    @Override
                    public void onSuccess(Boolean resultado) {
                        if (!isAdded()) return;
                        Toast.makeText(requireContext(), "¡Gracias por calificar!",
                                Toast.LENGTH_SHORT).show();
                        binding.pvEnviarCalificacionBtn.setEnabled(true);
                        cargarVendedor();
                    }

                    @Override
                    public void onError(String error) {
                        if (!isAdded()) return;
                        binding.pvEnviarCalificacionBtn.setEnabled(true);
                        Toast.makeText(requireContext(), error == null ? "Error" : error,
                                Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private static String estrellas(int n) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < 5; i++) s.append(i < n ? "★" : "☆");
        return s.toString();
    }
}
