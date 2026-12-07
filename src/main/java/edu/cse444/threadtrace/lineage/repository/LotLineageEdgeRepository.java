package edu.cse444.threadtrace.lineage.repository;

import edu.cse444.threadtrace.lineage.domain.LotLineageEdge;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface LotLineageEdgeRepository extends JpaRepository<LotLineageEdge, UUID> {

    List<LotLineageEdge> findByParentLotId(UUID parentLotId);
    List<LotLineageEdge> findByChildLotId(UUID childLotId);
    boolean existsByChildLotId(UUID childLotId);

    /**
     * QA1 & FR3: Backward trace from a carton/style lot up to all source fabric/spinning lots
     * using PostgreSQL Recursive CTE over covering index idx_lineage_child_parent.
     */
    @Query(value = """
            WITH RECURSIVE backward_tree AS (
                SELECT parent_lot_id, child_lot_id, allocated_quantity, allocated_ratio, 1 AS depth
                FROM lot_lineage_edges
                WHERE child_lot_id = :startLotId
                UNION ALL
                SELECT e.parent_lot_id, e.child_lot_id, e.allocated_quantity, e.allocated_ratio, bt.depth + 1
                FROM lot_lineage_edges e
                INNER JOIN backward_tree bt ON e.child_lot_id = bt.parent_lot_id
                WHERE bt.depth < :maxDepth
            )
            SELECT DISTINCT parent_lot_id, child_lot_id, allocated_quantity, allocated_ratio, depth
            FROM backward_tree
            ORDER BY depth ASC
            """, nativeQuery = true)
    List<Object[]> traceBackward(@Param("startLotId") UUID startLotId, @Param("maxDepth") int maxDepth);

    /**
     * QA1 & FR3: Forward trace from a source fabric lot down to all cartons, shipments, and buyers
     * using PostgreSQL Recursive CTE over covering index idx_lineage_parent_child.
     */
    @Query(value = """
            WITH RECURSIVE forward_tree AS (
                SELECT parent_lot_id, child_lot_id, allocated_quantity, allocated_ratio, 1 AS depth
                FROM lot_lineage_edges
                WHERE parent_lot_id = :startLotId
                UNION ALL
                SELECT e.parent_lot_id, e.child_lot_id, e.allocated_quantity, e.allocated_ratio, ft.depth + 1
                FROM lot_lineage_edges e
                INNER JOIN forward_tree ft ON e.parent_lot_id = ft.child_lot_id
                WHERE ft.depth < :maxDepth
            )
            SELECT DISTINCT parent_lot_id, child_lot_id, allocated_quantity, allocated_ratio, depth
            FROM forward_tree
            ORDER BY depth ASC
            """, nativeQuery = true)
    List<Object[]> traceForward(@Param("startLotId") UUID startLotId, @Param("maxDepth") int maxDepth);
}
