package duka.calpectechnologies.co.ke.service;

import duka.calpectechnologies.co.ke.dto.ExpenseRequest;
import duka.calpectechnologies.co.ke.dto.ExpenseResponse;
import duka.calpectechnologies.co.ke.entity.Expense;
import duka.calpectechnologies.co.ke.exception.ResourceNotFoundException;
import duka.calpectechnologies.co.ke.repository.ExpenseRepository;
import duka.calpectechnologies.co.ke.security.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class ExpenseService {

    private static final LocalDate MIN_DATE = LocalDate.of(2000, 1, 1);
    private static final LocalDate MAX_DATE = LocalDate.of(2100, 12, 31);

    private final ExpenseRepository expenseRepository;
    private final AuditLogService auditLogService;

    @Transactional(readOnly = true)
    public Page<ExpenseResponse> searchExpenses(String category, String search,
                                                LocalDate from, LocalDate to,
                                                Pageable pageable) {
        Long tenantId = TenantContext.getCurrentTenant();
        String categoryFilter = category == null || category.isBlank() ? null : category.trim();
        String needle = search == null ? null : search.trim();
        if (needle != null && needle.isEmpty()) {
            needle = null;
        }
        LocalDate start = from != null ? from : MIN_DATE;
        LocalDate end = to != null ? to : MAX_DATE;

        return expenseRepository.searchExpenses(tenantId, categoryFilter, needle, start, end, pageable)
                .map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public List<String> getCategories() {
        return expenseRepository.findDistinctCategories(TenantContext.getCurrentTenant());
    }

    @Transactional
    public ExpenseResponse createExpense(ExpenseRequest request) {
        Long tenantId = TenantContext.getCurrentTenant();
        Expense expense = Expense.builder()
                .tenantId(tenantId)
                .expenseDate(request.getExpenseDate())
                .category(request.getCategory().trim())
                .description(trimToNull(request.getDescription()))
                .amount(request.getAmount())
                .build();
        Expense saved = expenseRepository.save(expense);
        log.info("Expense recorded: {} {} for tenant {}", saved.getCategory(), saved.getAmount(), tenantId);
        auditLogService.recordTenantAction("expense", saved.getId(), "CREATE",
                "Expense recorded: " + saved.getCategory() + " " + saved.getAmount(), null, snapshot(saved));
        return toResponse(saved);
    }

    @Transactional
    public ExpenseResponse updateExpense(Long id, ExpenseRequest request) {
        Long tenantId = TenantContext.getCurrentTenant();
        Expense expense = expenseRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Expense not found: " + id));
        Map<String, Object> before = snapshot(expense);

        expense.setExpenseDate(request.getExpenseDate());
        expense.setCategory(request.getCategory().trim());
        expense.setDescription(trimToNull(request.getDescription()));
        expense.setAmount(request.getAmount());

        Expense saved = expenseRepository.save(expense);
        auditLogService.recordTenantAction("expense", saved.getId(), "UPDATE",
                "Expense updated: " + saved.getCategory() + " " + saved.getAmount(),
                before, snapshot(saved));
        return toResponse(saved);
    }

    @Transactional
    public void deleteExpense(Long id) {
        Long tenantId = TenantContext.getCurrentTenant();
        Expense expense = expenseRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Expense not found: " + id));
        expenseRepository.delete(expense);
        auditLogService.recordTenantAction("expense", id, "DELETE",
                "Expense deleted: " + expense.getCategory() + " " + expense.getAmount(),
                snapshot(expense), null);
    }

    private Map<String, Object> snapshot(Expense expense) {
        Map<String, Object> map = new HashMap<>();
        map.put("expenseDate", expense.getExpenseDate() != null ? expense.getExpenseDate().toString() : null);
        map.put("category", expense.getCategory());
        map.put("description", expense.getDescription());
        map.put("amount", expense.getAmount());
        return map;
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private ExpenseResponse toResponse(Expense expense) {
        return ExpenseResponse.builder()
                .id(expense.getId())
                .expenseDate(expense.getExpenseDate())
                .category(expense.getCategory())
                .description(expense.getDescription())
                .amount(expense.getAmount())
                .createdAt(expense.getCreatedAt())
                .build();
    }
}
