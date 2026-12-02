package com.umsa.tilcayoshop.ui.catalogo;

import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

import com.bumptech.glide.Glide;
import com.google.gson.JsonObject;
import com.umsa.tilcayoshop.R;
import com.umsa.tilcayoshop.core.session.SessionManager;
import com.umsa.tilcayoshop.core.ui.GlassSheetHelper;
import com.umsa.tilcayoshop.core.ui.SpringMotionHelper;
import com.umsa.tilcayoshop.core.util.ApiCallback;
import com.umsa.tilcayoshop.data.model.Articulo;
import com.umsa.tilcayoshop.databinding.BottomSheetPublicarArticuloBinding;
import com.umsa.tilcayoshop.data.repository.ArticuloRepository;

/** Bottom sheet para publicar o editar articulos con atributos dinamicos. */
public class PublicarArticuloBottomSheet extends BottomSheetDialogFragment {

    private BottomSheetPublicarArticuloBinding binding;
    private SessionManager session;
    private ArticuloRepository repositorio;
    private Uri fotoUri;
    private EditText extraUno;
    private EditText extraDos;
    private String extraClaveUno = "campo_1";
    private String extraClaveDos = "campo_2";
    private String categoria = "ROPA";
    private Articulo articuloEditar;
    private boolean modoEdicion = false;

    private final ActivityResultLauncher<String> selectorFoto =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri == null) return;
                fotoUri = uri;
                Glide.with(this).load(uri).centerCrop()
                        .placeholder(R.drawable.ic_camera).into(binding.pubFotoPreview);
            });

    /** Abre el formulario en modo edicion con los datos del articulo. */
    public static PublicarArticuloBottomSheet newInstanceEditar(Articulo articulo) {
        PublicarArticuloBottomSheet sheet = new PublicarArticuloBottomSheet();
        Bundle args = new Bundle();
        args.putBoolean("editar", true);
        sheet.setArguments(args);
        sheet.articuloEditar = articulo;
        return sheet;
    }

    @Nullable
    @Override
    public View onCreateView(LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = BottomSheetPublicarArticuloBinding.inflate(inflater, container, false);
        session = new SessionManager(requireContext());
        repositorio = new ArticuloRepository(requireContext());

        Bundle args = getArguments();
        modoEdicion = args != null && args.getBoolean("editar", false);
        binding.pubPublicarTitulo.setText(modoEdicion
                ? "Editar artículo" : "Publicar artículo");
        binding.btnConfirmarPublicar.setText(modoEdicion
                ? "✓ GUARDAR CAMBIOS" : "✓ PUBLICAR ARTÍCULO");

        binding.cerrarPublicarBtn.setOnClickListener(v -> dismiss());
        binding.pubElegirFotoBtn.setOnClickListener(v -> selectorFoto.launch("image/*"));

        String valorUno = "";
        String valorDos = "";
        if (modoEdicion && articuloEditar != null) {
            binding.pubTituloInput.setText(articuloEditar.titulo);
            binding.pubDescripcionInput.setText(articuloEditar.descripcion);
            binding.pubPrecioInput.setText(String.valueOf(articuloEditar.precioBase));
            binding.pubStockInput.setText(String.valueOf(articuloEditar.stock));
            binding.pubReservaInput.setText(String.valueOf(articuloEditar.montoReserva));
            binding.pubBloqueadoRadio.setChecked(articuloEditar.estaBloqueado());
            binding.pubDisponibleRadio.setChecked(!articuloEditar.estaBloqueado());
            categoria = articuloEditar.categoria;
            valorUno = articuloEditar.atributo(claveUnoPara(categoria));
            valorDos = articuloEditar.atributo(claveDosPara(categoria));
            if (valorUno.isEmpty()) valorUno = articuloEditar.atributo("campo_1");
            if (valorDos.isEmpty()) valorDos = articuloEditar.atributo("campo_2");
            if (!TextUtils.isEmpty(articuloEditar.imagenUrl)) {
                Glide.with(this).load(articuloEditar.imagenUrl).centerCrop()
                        .placeholder(R.drawable.ic_camera).into(binding.pubFotoPreview);
            }
        }

        String[] categorias = getResources().getStringArray(R.array.categorias_articulo);
        for (int i = 0; i < categorias.length; i++) {
            if (categorias[i].equals(categoria)) {
                binding.pubCategoriaSpinner.setSelection(i);
                break;
            }
        }
        binding.pubCategoriaSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                categoria = parent.getItemAtPosition(position).toString();
                construirExtras("", "");
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
        construirExtras(valorUno, valorDos);
        binding.pubFotoPreview.setClipToOutline(true);
        binding.btnConfirmarPublicar.setOnClickListener(v -> publicar());
        SpringMotionHelper.attachPressSpring(
                binding.cerrarPublicarBtn, binding.pubElegirFotoBtn, binding.btnConfirmarPublicar);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        GlassSheetHelper.apply(this, view);
    }

    private static String claveUnoPara(String categoria) {
        switch (categoria) {
            case "ROPA": return "talla";
            case "CELULARES":
            case "ELECTRONICA": return "marca_modelo";
            case "ELECTRODOMESTICOS": return "marca_potencia";
            case "COLLARES_JOYERIA":
            case "ACCESORIOS": return "material";
            default: return "medidas";
        }
    }

    private static String claveDosPara(String categoria) {
        switch (categoria) {
            case "ROPA": return "color";
            case "CELULARES":
            case "ELECTRONICA": return "especificacion";
            case "ELECTRODOMESTICOS": return "estado";
            case "COLLARES_JOYERIA":
            case "ACCESORIOS": return "tipo_medida";
            default: return "estado";
        }
    }

    private void construirExtras(String valorUno, String valorDos) {
        binding.pubAtributosContainer.removeAllViews();
        String hintUno;
        String hintDos;
        switch (categoria) {
            case "ROPA":
                extraClaveUno = "talla";
                extraClaveDos = "color";
                hintUno = "Talla (S, M, L, XL, Oversize)";
                hintDos = "Color";
                break;
            case "CELULARES":
            case "ELECTRONICA":
                extraClaveUno = "marca_modelo";
                extraClaveDos = "especificacion";
                hintUno = "Marca / Modelo";
                hintDos = "Almacenamiento / Especificación (128GB, Nuevo/Seminuevo)";
                break;
            case "ELECTRODOMESTICOS":
                extraClaveUno = "marca_potencia";
                extraClaveDos = "estado";
                hintUno = "Marca / Potencia";
                hintDos = "Estado (Nuevo / Seminuevo)";
                break;
            case "COLLARES_JOYERIA":
            case "ACCESORIOS":
                extraClaveUno = "material";
                extraClaveDos = "tipo_medida";
                hintUno = "Material (Acero, Plata, Baño de oro, etc.)";
                hintDos = "Tipo / Medida";
                break;
            default:
                extraClaveUno = "medidas";
                extraClaveDos = "estado";
                hintUno = "Medidas (ej. 45 cm)";
                hintDos = "Estado (Nuevo / Seminuevo)";
                break;
        }
        extraUno = nuevaCasilla(hintUno);
        extraDos = nuevaCasilla(hintDos);
        extraUno.setText(valorUno);
        extraDos.setText(valorDos);
        binding.pubAtributosContainer.addView(extraUno);
        binding.pubAtributosContainer.addView(extraDos);
    }

    private EditText nuevaCasilla(String hint) {
        EditText campo = new EditText(requireContext());
        campo.setBackgroundResource(R.drawable.bg_input_glass);
        campo.setHint(hint);
        campo.setTextColor(getResources().getColor(R.color.text_primary));
        campo.setHintTextColor(getResources().getColor(R.color.text_secondary));
        campo.setSingleLine(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = 10;
        campo.setLayoutParams(lp);
        return campo;
    }

    private void publicar() {
        String titulo = binding.pubTituloInput.getText().toString().trim();
        String descripcion = binding.pubDescripcionInput.getText().toString().trim();
        String precioTexto = binding.pubPrecioInput.getText().toString().trim();
        String stockTexto = binding.pubStockInput.getText().toString().trim();
        String reservaTexto = binding.pubReservaInput.getText().toString().trim();
        if (TextUtils.isEmpty(titulo)) {
            binding.pubTituloInput.setError("Ingresa un titulo");
            return;
        }
        if (TextUtils.isEmpty(precioTexto)) {
            binding.pubPrecioInput.setError("Ingresa el precio");
            return;
        }
        if (TextUtils.isEmpty(stockTexto)) {
            binding.pubStockInput.setError("Ingresa el stock");
            return;
        }
        double precio;
        int stock;
        double reservaCalculada;
        try {
            precio = Double.parseDouble(precioTexto);
            stock = Integer.parseInt(stockTexto);
            reservaCalculada = reservaTexto.isEmpty() ? 0 : Double.parseDouble(reservaTexto);
        } catch (NumberFormatException e) {
            Toast.makeText(requireContext(), "Revisa precio, reserva y stock", Toast.LENGTH_SHORT).show();
            return;
        }
        if (reservaCalculada < 0) reservaCalculada = 0;
        if (reservaCalculada > precio) reservaCalculada = precio;
        final double reservaFinal = reservaCalculada;

        String valorUno = extraUno == null ? "" : extraUno.getText().toString();
        String valorDos = extraDos == null ? "" : extraDos.getText().toString();
        JsonObject atributos = new JsonObject();
        atributos.addProperty(extraClaveUno, valorUno);
        atributos.addProperty(extraClaveDos, valorDos);
        atributos.addProperty("campo_1", valorUno);
        atributos.addProperty("campo_2", valorDos);
        String estado = binding.pubBloqueadoRadio.isChecked()
                ? "BLOQUEADO_LIVE" : "DISPONIBLE";

        cargando(true);
        ApiCallback<Articulo> alGuardar = new ApiCallback<Articulo>() {
            @Override
            public void onSuccess(Articulo resultado) {
                cargando(false);
                Toast.makeText(requireContext(), modoEdicion
                                ? "Artículo actualizado" : "Artículo publicado",
                        Toast.LENGTH_SHORT).show();
                dismiss();
            }

            @Override
            public void onError(String error) {
                cargando(false);
                Toast.makeText(requireContext(), error, Toast.LENGTH_SHORT).show();
            }
        };

        Runnable guardar = () -> {
            if (modoEdicion && articuloEditar != null) {
                Articulo a = articuloEditar;
                a.titulo = titulo;
                a.categoria = categoria;
                a.descripcion = descripcion;
                a.atributosExtra = atributos;
                a.precioBase = precio;
                a.montoReserva = reservaFinal;
                a.stock = stock;
                a.estadoVitrina = estado;
                if (fotoUri != null) {
                    repositorio.subirImagen(fotoUri, new ApiCallback<String>() {
                        @Override
                        public void onSuccess(String url) {
                            a.imagenUrl = url;
                            repositorio.actualizar(a, alGuardar);
                        }

                        @Override
                        public void onError(String error) {
                            cargando(false);
                            Toast.makeText(requireContext(), error, Toast.LENGTH_SHORT).show();
                        }
                    });
                } else {
                    repositorio.actualizar(a, alGuardar);
                }
            } else {
                if (fotoUri != null) {
                    repositorio.subirImagen(fotoUri, new ApiCallback<String>() {
                        @Override
                        public void onSuccess(String url) {
                            repositorio.publicar(session.getIdUsuario(), titulo, categoria,
                                    descripcion, atributos, precio, reservaFinal, stock, url, estado,
                                    alGuardar);
                        }

                        @Override
                        public void onError(String error) {
                            cargando(false);
                            Toast.makeText(requireContext(), error, Toast.LENGTH_SHORT).show();
                        }
                    });
                } else {
                    repositorio.publicar(session.getIdUsuario(), titulo, categoria, descripcion,
                            atributos, precio, reservaFinal, stock, "", estado, alGuardar);
                }
            }
        };
        guardar.run();
    }

    private void cargando(boolean activo) {
        binding.pubLoading.setVisibility(activo ? View.VISIBLE : View.GONE);
        binding.btnConfirmarPublicar.setEnabled(!activo);
    }
}
