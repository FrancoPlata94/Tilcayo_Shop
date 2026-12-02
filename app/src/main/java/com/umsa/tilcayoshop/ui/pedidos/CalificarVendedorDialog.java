package com.umsa.tilcayoshop.ui.pedidos;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

import com.umsa.tilcayoshop.R;
import com.umsa.tilcayoshop.core.ui.GlassSheetHelper;
import com.umsa.tilcayoshop.core.ui.SpringMotionHelper;
import com.umsa.tilcayoshop.core.util.ApiCallback;
import com.umsa.tilcayoshop.data.repository.PedidoRepository;
import com.umsa.tilcayoshop.databinding.SheetCalificarBinding;

/** Calificacion de 1 a 5 estrellas con comentario. */
public class CalificarVendedorDialog extends BottomSheetDialogFragment {

    private SheetCalificarBinding binding;
    private PedidoRepository repositorio;
    private String pedidoId = "";
    private String idVendedor = "";
    private String idComprador = "";

    public static CalificarVendedorDialog newInstance(String pedidoId, String idVendedor,
                                                      String idComprador) {
        CalificarVendedorDialog dialog = new CalificarVendedorDialog();
        Bundle args = new Bundle();
        args.putString("pedidoId", pedidoId);
        args.putString("idVendedor", idVendedor);
        args.putString("idComprador", idComprador);
        dialog.setArguments(args);
        return dialog;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Bundle args = getArguments();
        if (args != null) {
            pedidoId = args.getString("pedidoId", "");
            idVendedor = args.getString("idVendedor", "");
            idComprador = args.getString("idComprador", "");
        }
        repositorio = new PedidoRepository(requireContext());
    }

    @Nullable
    @Override
    public View onCreateView(LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = SheetCalificarBinding.inflate(inflater, container, false);
        binding.calificarEnviarBtn.setOnClickListener(v -> {
            int puntaje = (int) binding.calificarRating.getRating();
            if (puntaje < 1) {
                Toast.makeText(requireContext(), "Selecciona al menos una estrella",
                        Toast.LENGTH_SHORT).show();
                return;
            }
            String comentario = binding.calificarComentario.getText().toString().trim();
            binding.calificarEnviarBtn.setEnabled(false);
            repositorio.calificar(pedidoId, idVendedor, idComprador, puntaje, comentario,
                    new ApiCallback<String>() {
                        @Override
                        public void onSuccess(String result) {
                            Toast.makeText(requireContext(), "¡Gracias por calificar!",
                                    Toast.LENGTH_SHORT).show();
                            dismiss();
                        }

                        @Override
                        public void onError(String error) {
                            binding.calificarEnviarBtn.setEnabled(true);
                            Toast.makeText(requireContext(), error, Toast.LENGTH_SHORT).show();
                        }
                    });
        });
        SpringMotionHelper.attachPressSpring(binding.calificarEnviarBtn);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        GlassSheetHelper.apply(this, view);
    }
}
