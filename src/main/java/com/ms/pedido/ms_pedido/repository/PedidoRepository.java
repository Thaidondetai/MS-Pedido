package com.ms.pedido.ms_pedido.repository;

import com.ms.pedido.ms_pedido.model.EstadoPedido;
import com.ms.pedido.ms_pedido.model.Pedido;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface PedidoRepository extends JpaRepository<Pedido, Long> {
    List<Pedido> findByIdUsuarioOrderByFechaPedidoDesc(String idUsuario);
    List<Pedido> findByEstadoOrderByFechaPedidoDesc(EstadoPedido estado);
}