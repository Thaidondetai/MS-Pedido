package com.ms.pedido.ms_pedido.controller;

import com.ms.pedido.ms_pedido.dto.PedidoRequestDTO;
import com.ms.pedido.ms_pedido.dto.PedidoResponseDTO;
import com.ms.pedido.ms_pedido.model.EstadoPedido;
import com.ms.pedido.ms_pedido.service.PedidoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/pedidos")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class PedidoController {

    private final PedidoService pedidoService;

    @PostMapping
    public ResponseEntity<PedidoResponseDTO> crearPedido(@Valid @RequestBody PedidoRequestDTO request) {
        PedidoResponseDTO response = pedidoService.crearPedido(request);
        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    @GetMapping("/pendientes-sag")
    public ResponseEntity<List<PedidoResponseDTO>> obtenerPedidosPendientesSag() {
        return ResponseEntity.ok(pedidoService.obtenerPedidosPendientesSag());
    }

    @GetMapping("/usuario/{idUsuario}/pendiente")
    public ResponseEntity<PedidoResponseDTO> obtenerPedidoPendiente(
            @PathVariable String idUsuario,
            @RequestParam(required = false) Long idPedido) {
        PedidoResponseDTO pedido = pedidoService.obtenerPedidoPendienteUsuario(idUsuario, idPedido);
        if (pedido == null) {
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.ok(pedido);
    }

    @GetMapping("/usuario/{idUsuario}")
    public ResponseEntity<List<PedidoResponseDTO>> obtenerPedidosPorUsuario(@PathVariable String idUsuario) {
        List<PedidoResponseDTO> pedidos = pedidoService.obtenerPedidosPorUsuario(idUsuario);
        return ResponseEntity.ok(pedidos);
    }

    @GetMapping("/{idPedido}")
    public ResponseEntity<PedidoResponseDTO> obtenerPedidoPorId(@PathVariable Long idPedido) {
        PedidoResponseDTO pedido = pedidoService.obtenerPedidoPorId(idPedido);
        return ResponseEntity.ok(pedido);
    }

    @PatchMapping("/{idPedido}/aprobar-sag")
    public ResponseEntity<PedidoResponseDTO> aprobarValidacionSag(@PathVariable Long idPedido) {
        return ResponseEntity.ok(pedidoService.aprobarValidacionSag(idPedido));
    }

    @PatchMapping("/{id}/estado")
    public ResponseEntity<PedidoResponseDTO> actualizarEstado(
            @PathVariable Long id,
            @RequestParam EstadoPedido estado) {
        PedidoResponseDTO pedidoActualizado = pedidoService.actualizarEstado(id, estado);
        return ResponseEntity.ok(pedidoActualizado);
    }

    @PostMapping("/{idPedido}/iniciar-pago")
    public ResponseEntity<PedidoResponseDTO> iniciarPagoExistente(@PathVariable Long idPedido) {
        PedidoResponseDTO response = pedidoService.iniciarPagoPedidoExistente(idPedido);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/iniciar-pago")
    public ResponseEntity<PedidoResponseDTO> iniciarPago(@Valid @RequestBody PedidoRequestDTO request) {
        PedidoResponseDTO response = pedidoService.crearPedido(request);
        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }
}