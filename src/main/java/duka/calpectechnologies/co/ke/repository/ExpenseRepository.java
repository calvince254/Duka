package duka.calpectechnologies.co.ke.repository;

import duka.calpectechnologies.co.ke.entity.Expense;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface ExpenseRepository extends JpaRepository<Expense, Long> {

    @Query("SELECT e FROM Expense e WHERE e.id = :id AND e.tenantId = :tenantId")
    Optional<Expense> findByIdAndTenantId(@Param("id") Long id, @Param("tenantId") Long tenantId);

    @Query("SELECT e FROM Expense e WHERE e.tenantId = :tenantId " +
           "AND (:category IS NULL OR e.category = :category) " +
           "AND e.expenseDate >= :start AND e.expenseDate <= :end " +
           "AND (:search IS NULL " +
           "  OR LOWER(e.category) LIKE LOWER(CONCAT('%', :search, '%')) " +
           "  OR LOWER(e.description) LIKE LOWER(CONCAT('%', :search, '%')))")
    Page<Expense> searchExpenses(@Param("tenantId") Long tenantId,
                                 @Param("category") String category,
                                 @Param("search") String search,
                                 @Param("start") LocalDate start,
                                 @Param("end") LocalDate end,
                                 Pageable pageable);

    @Query("SELECT e FROM Expense e WHERE e.tenantId = :tenantId " +
           "AND e.expenseDate >= :start AND e.expenseDate <= :end " +
           "ORDER BY e.expenseDate DESC, e.id DESC")
    List<Expense> findByTenantIdAndDateRange(@Param("tenantId") Long tenantId,
                                             @Param("start") LocalDate start,
                                             @Param("end") LocalDate end);

    @Query("SELECT COALESCE(SUM(e.amount), 0) FROM Expense e WHERE e.tenantId = :tenantId " +
           "AND e.expenseDate >= :start AND e.expenseDate <= :end")
    BigDecimal sumAmountInRange(@Param("tenantId") Long tenantId,
                                @Param("start") LocalDate start,
                                @Param("end") LocalDate end);

    @Query("SELECT DISTINCT e.category FROM Expense e WHERE e.tenantId = :tenantId ORDER BY e.category")
    List<String> findDistinctCategories(@Param("tenantId") Long tenantId);
}
