package com.umsa.tilcayoshop.ui.pedidos;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

import com.umsa.tilcayoshop.R;
import com.umsa.tilcayoshop.core.session.SessionManager;
import com.umsa.tilcayoshop.core.ui.GlassSheetHelper;
import com.umsa.tilcayoshop.core.ui.SpringMotionHelper;
import com.umsa.tilcayoshop.core.util.ApiCallback;
import com.umsa.tilcayoshop.data.model.MensajeChat;
import com.umsa.tilcayoshop.data.repository.ChatRepository;
import com.umsa.tilcayoshop.databinding.ItemMensajeChatBinding;
import com.umsa.tilcayoshop.databinding.SheetChatPedidoBinding;

import java.util.ArrayList;
import java.util.List;

/** Chat post-venta conectado a mensajes_pedido. */
public class ChatPedidoBottomSheet extends BottomSheetDialogFragment {

    private SheetChatPedidoBinding binding;
    private ChatRepository repositorio;
    private SessionManager session;
    private String pedidoId = "";
    private String otroId = "";
    private String otroNombre = "";
    private final List<MensajeChat> mensajes = new ArrayList<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Adapter adapter;

    private final Runnable sondear = new Runnable() {
        @Override
        public void run() {
            cargar();
            handler.postDelayed(this, 2000);
        }
    };

    public static ChatPedidoBottomSheet newInstance(String pedidoId, String otroId,
                                                    String otroNombre) {
        ChatPedidoBottomSheet sheet = new ChatPedidoBottomSheet();
        Bundle args = new Bundle();
        args.putString("pedidoId", pedidoId == null ? "" : pedidoId);
        args.putString("otroId", otroId == null ? "" : otroId);
        args.putString("otroNombre", otroNombre == null ? "" : otroNombre);
        sheet.setArguments(args);
        return sheet;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Bundle a = getArguments();
        if (a != null) {
            pedidoId = a.getString("pedidoId", "");
            otroId = a.getString("otroId", "");
            otroNombre = a.getString("otroNombre", "");
        }
        repositorio = new ChatRepository(requireContext());
        session = new SessionManager(requireContext());
    }

    @Nullable
    @Override
    public View onCreateView(LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = SheetChatPedidoBinding.inflate(inflater, container, false);
        adapter = new Adapter();
        binding.chatPedidoRecycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.chatPedidoRecycler.setAdapter(adapter);
        binding.btnEnviarMensajePedido.setOnClickListener(v -> enviar());
        SpringMotionHelper.attachPressSpring(binding.btnEnviarMensajePedido);
        handler.post(sondear);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        GlassSheetHelper.apply(this, view);
    }

    private void cargar() {
        if (pedidoId.isEmpty() || !isAdded()) return;
        repositorio.listarPedido(pedidoId, new ApiCallback<List<MensajeChat>>() {
            @Override
            public void onSuccess(List<MensajeChat> resultado) {
                if (!isAdded()) return;
                mensajes.clear();
                mensajes.addAll(resultado);
                adapter.notifyDataSetChanged();
                binding.chatPedidoRecycler.scrollToPosition(Math.max(0, mensajes.size() - 1));
            }

            @Override
            public void onError(String error) {
                // Se mantiene el historial previo.
            }
        });
    }

    private void enviar() {
        String texto = binding.etMensajePedido.getText().toString().trim();
        if (TextUtils.isEmpty(texto)) return;
        if (pedidoId.isEmpty()) {
            Toast.makeText(requireContext(), "Pedido no disponible", Toast.LENGTH_SHORT).show();
            return;
        }
        binding.etMensajePedido.setText("");
        String alias = session.getNombre();
        String rol = session.esVendedor() ? "VENDEDOR" : "COMPRADOR";
        repositorio.enviarPedido(pedidoId, session.getIdUsuario(), alias, rol, texto,
                new ApiCallback<MensajeChat>() {
                    @Override
                    public void onSuccess(MensajeChat mensaje) {
                        cargar();
                    }

                    @Override
                    public void onError(String error) {
                        if (isAdded()) Toast.makeText(requireContext(), error,
                                Toast.LENGTH_SHORT).show();
                    }
                });
    }

    @Override
    public void onDestroyView() {
        handler.removeCallbacks(sondear);
        super.onDestroyView();
    }

    private class Adapter extends androidx.recyclerview.widget.RecyclerView.Adapter<Adapter.VH> {
        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemMensajeChatBinding.inflate(LayoutInflater.from(parent.getContext()),
                    parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            MensajeChat m = mensajes.get(position);
            String badge = m.esVendedor() ? "[VENDEDOR] " : "[COMPRADOR] ";
            h.binding.chatMensajeTexto.setText(badge + m.nombreMostrado() + ": "
                    + m.textoSeguro());
            h.binding.chatMensajeTexto.setTextColor(ContextCompat.getColor(
                    requireContext(),
                    m.esVendedor() ? R.color.accent_cyan : R.color.text_primary));
        }

        @Override
        public int getItemCount() {
            return mensajes.size();
        }

        class VH extends androidx.recyclerview.widget.RecyclerView.ViewHolder {
            final ItemMensajeChatBinding binding;

            VH(ItemMensajeChatBinding b) {
                super(b.getRoot());
                binding = b;
            }
        }
    }
}
