package com.ms.pedido.ms_pedido.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ms.pedido.ms_pedido.dto.CompraConfirmadaEventoDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.kinesis.KinesisClient;
import software.amazon.awssdk.services.kinesis.model.GetRecordsRequest;
import software.amazon.awssdk.services.kinesis.model.GetRecordsResponse;
import software.amazon.awssdk.services.kinesis.model.GetShardIteratorRequest;
import software.amazon.awssdk.services.kinesis.model.GetShardIteratorResponse;
import software.amazon.awssdk.services.kinesis.model.ListShardsRequest;
import software.amazon.awssdk.services.kinesis.model.ListShardsResponse;
import software.amazon.awssdk.services.kinesis.model.Record;
import software.amazon.awssdk.services.kinesis.model.ResourceNotFoundException;
import software.amazon.awssdk.services.kinesis.model.Shard;
import software.amazon.awssdk.services.kinesis.model.ShardIteratorType;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
@Slf4j
public class KinesisConsumerService {

    private final KinesisClient kinesisClient;
    private final ObjectMapper objectMapper;

    @Value("${app.kinesis.consumer.enabled:false}")
    private boolean consumerEnabled;

    @Value("${app.kinesis.stream-name:petly-pedidos-pagados-stream}")
    private String streamName;

    @Value("${app.kinesis.consumer.max-records:25}")
    private int maxRecords;

    // Iterador actual por shardId
    private final Map<String, String> shardIterators = new ConcurrentHashMap<>();

    // Registro simple de secuencia ya procesada por shard para idempotencia básica
    private final Map<String, String> lastProcessedSequenceByShard = new ConcurrentHashMap<>();
    private final Set<String> processedSequenceNumbers = ConcurrentHashMap.newKeySet();

    @Scheduled(fixedDelayString = "${app.kinesis.consumer.poll-delay-ms:15000}")
    public void consumirEventosCompraConfirmada() {
        if (!consumerEnabled) {
            return;
        }

        try {
            ListShardsResponse shardsResponse = kinesisClient.listShards(
                    ListShardsRequest.builder().streamName(streamName).build()
            );

            if (shardsResponse.shards() == null || shardsResponse.shards().isEmpty()) {
                return;
            }

            for (Shard shard : shardsResponse.shards()) {
                String shardId = shard.shardId();
                String iterator = shardIterators.get(shardId);

                if (iterator == null) {
                    GetShardIteratorResponse iteratorResponse = kinesisClient.getShardIterator(
                            GetShardIteratorRequest.builder()
                                    .streamName(streamName)
                                    .shardId(shardId)
                                    .shardIteratorType(ShardIteratorType.TRIM_HORIZON)
                                    .build()
                    );
                    iterator = iteratorResponse.shardIterator();
                }

                if (iterator == null) {
                    continue;
                }

                GetRecordsResponse recordsResponse = kinesisClient.getRecords(
                        GetRecordsRequest.builder()
                                .shardIterator(iterator)
                                .limit(maxRecords)
                                .build()
                );

                // Actualiza siempre el siguiente iterador para no quedar pegado
                shardIterators.put(shardId, recordsResponse.nextShardIterator());

                for (Record record : recordsResponse.records()) {
                    procesarRegistro(shardId, record);
                }
            }
        } catch (ResourceNotFoundException e) {
            log.warn("El stream de Kinesis '{}' aún no existe o fue eliminado. Se reintentará en el próximo ciclo.", streamName);
        } catch (Exception e) {
            log.error("Error general al consultar registros en Kinesis para el stream '{}'", streamName, e);
        }
    }

    private void procesarRegistro(String shardId, Record record) {
        String seq = record.sequenceNumber();
        String dedupKey = shardId + ":" + seq;

        if (!processedSequenceNumbers.add(dedupKey)) {
            log.debug("Registro duplicado omitido. Shard: {}, SequenceNumber: {}", shardId, seq);
            return;
        }

        try {
            String rawJson = record.data().asString(StandardCharsets.UTF_8);
            CompraConfirmadaEventoDTO evento = objectMapper.readValue(rawJson, CompraConfirmadaEventoDTO.class);

            log.info(
                    "Evento recibido desde Kinesis -> EventId: {}, Tipo: {}, PedidoId: {}, Usuario: {}, Monto: {}, Exotico: {}, SAG: {}, Shard: {}, Seq: {}",
                    evento.getEventId(),
                    evento.getEventType(),
                    evento.getIdPedido(),
                    evento.getIdUsuario(),
                    evento.getMontoTotal(),
                    evento.isContieneProductosExoticos(),
                    evento.getNumeroRegistroSag(),
                    shardId,
                    seq
            );

            lastProcessedSequenceByShard.put(shardId, seq);

            // Aquí puedes disparar lógica adicional de negocio/auditoría/notificación
            // si el evento corresponde a COMPRA_CONFIRMADA.

        } catch (Exception e) {
            // Se remueve la clave para permitir inspección o reintento manual si se requiere,
            // pero no se lanza excepción al loop del shard para no detener otros registros.
            processedSequenceNumbers.remove(dedupKey);
            log.error(
                    "Error al deserializar o procesar registro de Kinesis. Shard: {}, SequenceNumber: {}, PartitionKey: {}",
                    shardId,
                    seq,
                    record.partitionKey(),
                    e
            );
        }
    }
}