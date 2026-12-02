package com.umsa.tilcayoshop.ui.asistente;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

import com.umsa.tilcayoshop.MainActivity;
import com.umsa.tilcayoshop.R;
import com.umsa.tilcayoshop.core.ui.EdgeToEdgeHelper;
import com.umsa.tilcayoshop.core.ui.GlassSheetHelper;
import com.umsa.tilcayoshop.core.ui.SpringMotionHelper;
import com.umsa.tilcayoshop.core.util.ApiCallback;
import com.umsa.tilcayoshop.data.model.MensajeAsistente;
import com.umsa.tilcayoshop.data.repository.AsistenteRepository;
import com.umsa.tilcayoshop.databinding.ItemMensajeBinding;
import com.umsa.tilcayoshop.databinding.SheetAsistenteBinding;
import com.umsa.tilcayoshop.ui.live.SalaEnVivoActivity;

import java.util.ArrayList;
import java.util.List;

/** Panel del asistente virtual con chips rapidos y respuestas de Supabase. */
public class AsistenteGatoBottomSheet extends BottomSheetDialogFragment {

    private SheetAsistenteBinding binding;
    private AsistenteRepository repositorio;
    private final List<MensajeAsistente> mensajes = new ArrayList<>();
    private MensajeAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = SheetAsistenteBinding.inflate(inflater, container, false);
        repositorio = new AsistenteRepository(requireContext());

        mensajes.add(MensajeAsistente.texto(
                "¡Hola! Soy el Gato Tilcayo 🐾 Preguntame por lives, subastas, ropa, "
                        + "peluches o electrodomesticos.", false));
        adapter = new MensajeAdapter();
        binding.asistenteRecycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.asistenteRecycler.setAdapter(adapter);

        binding.asistenteCerrarBtn.setOnClickListener(v -> dismiss());
        binding.asistenteEnviarBtn.setOnClickListener(v -> {
            String texto = binding.asistenteInput.getText().toString().trim();
            if (!texto.isEmpty()) enviar(texto);
        });

        int chipMargin = EdgeToEdgeHelper.dpToPx(requireContext(), 8f);
        int chipPadH = EdgeToEdgeHelper.dpToPx(requireContext(), 14f);
        int chipHeight = EdgeToEdgeHelper.dpToPx(requireContext(), 44f);
        for (String chipTexto : AsistenteRepository.CHIPS) {
            Button chip = new Button(requireContext());
            chip.setText(chipTexto);
            chip.setAllCaps(false);
            chip.setTextSize(12f);
            chip.setStateListAnimator(null);
            chip.setPadding(chipPadH, 0, chipPadH, 0);
            chip.setBackgroundResource(R.drawable.bg_chip);
            chip.setTextColor(ContextCompat.getColor(requireContext(), R.color.accent_cyan));
            android.widget.LinearLayout.LayoutParams lp =
                    new android.widget.LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT, chipHeight);
            lp.setMarginEnd(chipMargin);
            chip.setLayoutParams(lp);
            chip.setOnClickListener(v -> enviar(chip.getText().toString()));
            SpringMotionHelper.attachPressSpring(chip);
            binding.asistenteChips.addView(chip);
        }
        SpringMotionHelper.attachPressSpring(binding.asistenteCerrarBtn, binding.asistenteEnviarBtn);
        adapter.notifyItemInserted(0);
        binding.asistenteRecycler.scrollToPosition(mensajes.size() - 1);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        GlassSheetHelper.apply(this, view);
    }

    private void enviar(String texto) {
        binding.asistenteInput.setText("");
        mensajes.add(MensajeAsistente.texto(texto, true));
        adapter.notifyItemInserted(mensajes.size() - 1);
        binding.asistenteLoading.setVisibility(View.VISIBLE);
        repositorio.responder(texto, new ApiCallback<List<MensajeAsistente>>() {
            @Override
            public void onSuccess(List<MensajeAsistente> resultado) {
                if (!isAdded()) return;
                binding.asistenteLoading.setVisibility(View.GONE);
                int inicio = mensajes.size();
                mensajes.addAll(resultado);
                adapter.notifyItemRangeInserted(inicio, resultado.size());
                binding.asistenteRecycler.scrollToPosition(mensajes.size() - 1);
            }

            @Override
            public void onError(String error) {
                if (!isAdded()) return;
                binding.asistenteLoading.setVisibility(View.GONE);
                mensajes.add(MensajeAsistente.texto("No pude consultar ahora: " + error, false));
                adapter.notifyItemInserted(mensajes.size() - 1);
                binding.asistenteRecycler.scrollToPosition(mensajes.size() - 1);
            }
        });
    }

    private void abrirResultado(MensajeAsistente mensaje) {
        if ("LIVE".equals(mensaje.accion)) {
            Intent intent = new Intent(requireContext(), SalaEnVivoActivity.class);
            intent.putExtra("salaId", mensaje.idReferencia);
            startActivity(intent);
            dismiss();
        } else if ("CATALOGO".equals(mensaje.accion)) {
            if (requireActivity() instanceof MainActivity) {
                ((MainActivity) requireActivity()).irACatalogo();
            }
            Toast.makeText(requireContext(), "Articulo: " + mensaje.titulo, Toast.LENGTH_SHORT).show();
            dismiss();
        }
    }

    private class MensajeAdapter extends androidx.recyclerview.widget.RecyclerView.Adapter<MensajeAdapter.VH> {

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemMensajeBinding.inflate(LayoutInflater.from(parent.getContext()),
                    parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            MensajeAsistente m = mensajes.get(position);
            h.binding.mensajeTexto.setVisibility(
                    m.tipo == MensajeAsistente.TIPO_TEXTO ? View.VISIBLE : View.GONE);
            h.binding.mensajeTarjeta.setVisibility(
                    m.tipo == MensajeAsistente.TIPO_TARJETA ? View.VISIBLE : View.GONE);
            if (m.tipo == MensajeAsistente.TIPO_TEXTO) {
                h.binding.mensajeTexto.setText(m.texto);
                h.binding.mensajeRoot.setBackgroundResource(m.esUsuario
                        ? R.drawable.bg_glass_card_magenta : R.drawable.bg_glass_card);
            } else {
                h.binding.tarjetaTitulo.setText(m.titulo);
                h.binding.tarjetaSubtitulo.setText(m.subtitulo);
                h.binding.tarjetaBoton.setText("LIVE".equals(m.accion)
                        ? "Ir al Live" : "Ver en Catálogo");
                h.binding.tarjetaBoton.setOnClickListener(v -> abrirResultado(m));
            }
        }

        @Override
        public int getItemCount() {
            return mensajes.size();
        }

        class VH extends androidx.recyclerview.widget.RecyclerView.ViewHolder {
            final ItemMensajeBinding binding;

            VH(ItemMensajeBinding b) {
                super(b.getRoot());
                binding = b;
            }
        }
    }
}
