package com.caminando.inventario.repository;

import com.caminando.inventario.domain.Producto;
import com.caminando.inventario.domain.UsoProducto;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductoRepository extends JpaRepository<Producto, Long> {

    /**
     * Catalogo por nombre. Con {@code uso} solo trae los que sirven para eso
     * (AMBOS cuenta en los dos); los inactivos solo si se piden.
     */
    @Query("""
            select p from Producto p
            where (:uso is null or p.uso = :uso or p.uso = com.caminando.inventario.domain.UsoProducto.AMBOS)
              and (:incluirInactivos = true or p.activo = true)
            order by p.nombre
            """)
    List<Producto> buscar(@Param("uso") UsoProducto uso, @Param("incluirInactivos") boolean incluirInactivos);
}
