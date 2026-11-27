package com.ms.pedido.ms_pedido.dto;

import com.ms.pedido.ms_pedido.model.EstadoPedido;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompraConfirmadaEventoDTO {

    private String eventId;
    private String eventType;
    private LocalDateTime occurredAt;

    private Long idPedido;
    private String idUsuario;
    private LocalDateTime fechaPedido;
    private EstadoPedido estado;
    private BigDecimal montoTotal;
    private String metodoPago;
    private boolean contieneProductosExoticos;
    private String numeroRegistroSag;
    private List<DetallePedidoDTO> detalles;
}