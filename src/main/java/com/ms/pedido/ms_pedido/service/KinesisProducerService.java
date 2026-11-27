package com.ms.pedido.ms_pedido.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ms.pedido.ms_pedido.dto.CompraConfirmadaEventoDTO;
import com.ms.pedido.ms_pedido.dto.DetallePedidoDTO;
import com.ms.pedido.ms_pedido.dto.PedidoResponseDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.services.kinesis.KinesisClient;
import software.amazon.awssdk.services.kinesis.model.PutRecordRequest;
import software.amazon.awssdk.services.kinesis.model.PutRecordResponse;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class KinesisProducerService {

    private final KinesisClient kinesisClient;
    private final ObjectMapper objectMapper;

    @Value("${app.kinesis.enabled:true}")
    private boolean kinesisEnabled;

    @Value("${app.kinesis.stream-name:petly-pedidos-pagados-stream}")
    private String streamName;

    public void publicarCompraConfirmada(PedidoResponseDTO pedido) {
        if (!kinesisEnabled) {
            log.info("Publicación a Kinesis deshabilitada (app.kinesis.enabled=false). Pedido ID: {}", pedido.getIdPedido());
            return;
        }

        try {
            List<DetallePedidoDTO> detalles = pedido.getDetalles() != null
                    ? pedido.getDetalles()
                    : Collections.emptyList();

            boolean tieneExoticos = detalles.stream()
                    .anyMatch(d -> Boolean.TRUE.equals(d.getRequiereSag()));

            String numeroSag = pedido.getCertificadoSag() != null
                    ? pedido.getCertificadoSag().getNumeroRegistroSag()
                    : null;

            CompraConfirmadaEventoDTO evento = CompraConfirmadaEventoDTO.builder()
                    .eventId(UUID.randomUUID().toString())
                    .eventType("COMPRA_CONFIRMADA")
                    .occurredAt(LocalDateTime.now())
                    .idPedido(pedido.getIdPedido())
                    .idUsuario(pedido.getIdUsuario())
                    .fechaPedido(pedido.getFechaPedido())
                    .estado(pedido.getEstado())
                    .montoTotal(pedido.getMontoTotal())
                    .metodoPago(pedido.getMetodoPago())
                    .contieneProductosExoticos(tieneExoticos)
                    .numeroRegistroSag(numeroSag)
                    .detalles(detalles)
                    .build();

            String jsonPayload = objectMapper.writeValueAsString(evento);
            String partitionKey = pedido.getIdPedido() != null
                    ? String.valueOf(pedido.getIdPedido())
                    : UUID.randomUUID().toString();

            PutRecordRequest request = PutRecordRequest.builder()
                    .streamName(streamName)
                    .partitionKey(partitionKey)
                    .data(SdkBytes.fromString(jsonPayload, StandardCharsets.UTF_8))
                    .build();

            PutRecordResponse putResponse = kinesisClient.putRecord(request);

            log.info(
                    "Evento COMPRA_CONFIRMADA enviado a Kinesis. Pedido ID: {}, ShardId: {}, SequenceNumber: {}",
                    pedido.getIdPedido(),
                    putResponse.shardId(),
                    putResponse.sequenceNumber()
            );
        } catch (Exception e) {
            log.error("Error al publicar evento COMPRA_CONFIRMADA en Kinesis para el pedido ID: {}", pedido.getIdPedido(), e);
            throw new RuntimeException("Error al publicar evento de compra confirmada en Kinesis", e);
        }
    }
}