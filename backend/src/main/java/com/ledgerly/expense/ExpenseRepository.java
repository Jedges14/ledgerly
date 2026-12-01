package com.ledgerly.expense;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Callers always include the user id in the query (directly or via a Specification). */
public interface ExpenseRepository extends JpaRepository<Expense, Long>, JpaSpecificationExecutor<Expense> {

    @EntityGraph(attributePaths = "category")
    Optional<Expense> findByIdAndUserId(Long id, Long userId);

    @Override
    @EntityGraph(attributePaths = "category")
    Page<Expense> findAll(Specification<Expense> spec, Pageable pageable);

    /** Sum of expenses per category for a user in [from, to] (inclusive dates), largest first. */
    @Query("select new com.ledgerly.expense.CategoryTotal(e.category.name, sum(e.amount)) from Expense e"
            + " where e.userId = :userId and e.expenseDate >= :from and e.expenseDate <= :to"
            + " group by e.category.name order by sum(e.amount) desc, e.category.name")
    List<CategoryTotal> totalsByCategory(@Param("userId") Long userId, @Param("from") LocalDate from,
                                         @Param("to") LocalDate to);
}
