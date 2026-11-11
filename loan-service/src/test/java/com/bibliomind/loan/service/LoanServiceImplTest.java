package com.bibliomind.loan.service;

import com.bibliomind.loan.client.BookServiceAdapter;
import com.bibliomind.loan.dto.BookInfo;
import com.bibliomind.loan.dto.LoanDetailsResponse;
import com.bibliomind.loan.dto.LoanRequest;
import com.bibliomind.loan.dto.LoanResponse;
import com.bibliomind.loan.entity.Loan;
import com.bibliomind.loan.entity.LoanStatus;
import com.bibliomind.loan.repository.IdempotencyRepository;
import com.bibliomind.loan.repository.LoanRepository;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.cache.annotation.AnnotationCacheOperationSource;
import org.springframework.cache.interceptor.CacheInterceptor;
import org.springframework.cache.interceptor.SimpleCacheResolver;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.data.redis.serializer.JdkSerializationRedisSerializer;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LoanServiceImplTest {

    @Mock
    private LoanRepository loanRepository;

    @Mock
    private IdempotencyRepository idempotencyRepository;

    @Mock
    private BookServiceAdapter bookService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private LoanServiceImpl loanService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(loanService, "loanDurationDays", 14);
        ReflectionTestUtils.setField(loanService, "maxActivePerUser", 3);
    }

    @Test
    void createsLoanThroughSingleStockUpdateOperation() {
        when(idempotencyRepository.findByIdempotencyKey("request-1")).thenReturn(Optional.empty());
        when(loanRepository.existsByUserIdAndItemsBookIdAndStatus(12L, 7L, LoanStatus.ONGOING)).thenReturn(false);
        when(loanRepository.countDistinctBooksByUserIdAndStatus(12L, LoanStatus.ONGOING)).thenReturn(0L);
        when(loanRepository.saveAndFlush(any(Loan.class))).thenAnswer(invocation -> {
            Loan loan = invocation.getArgument(0);
            loan.setId(42L);
            return loan;
        });

        when(bookService.getBook(7L)).thenReturn(book(7L));

        loanService.create("request-1", new LoanRequest(12L, 7L, "user@example.com"));

        verify(bookService).getBook(7L);
        verify(bookService).updateStock(7L, -1);
    }

    @Test
    void createsOneLoanAndUpdatesStockForEveryBook() {
        when(idempotencyRepository.findByIdempotencyKey("request-many")).thenReturn(Optional.empty());
        when(loanRepository.existsByUserIdAndItemsBookIdAndStatus(12L, 7L, LoanStatus.ONGOING))
                .thenReturn(false);
        when(loanRepository.existsByUserIdAndItemsBookIdAndStatus(12L, 8L, LoanStatus.ONGOING))
                .thenReturn(false);
        when(loanRepository.countDistinctBooksByUserIdAndStatus(12L, LoanStatus.ONGOING)).thenReturn(0L);
        when(loanRepository.saveAndFlush(any(Loan.class))).thenAnswer(invocation -> {
            Loan loan = invocation.getArgument(0);
            loan.setId(43L);
            return loan;
        });

        when(bookService.getBook(7L)).thenReturn(book(7L));
        when(bookService.getBook(8L)).thenReturn(book(8L));

        loanService.create("request-many",
                new LoanRequest(12L, List.of(7L, 8L), "user@example.com"));

        verify(bookService).updateStock(7L, -1);
        verify(bookService).updateStock(8L, -1);
    }

    @Test
    void rejectsDuplicateBookInSameLoanRequest() {
        when(idempotencyRepository.findByIdempotencyKey("request-duplicate")).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class,
                () -> loanService.create("request-duplicate",
                        new LoanRequest(12L, List.of(7L, 7L), "user@example.com")));

        verify(bookService, never()).updateStock(anyLong(), anyInt());
    }

    @Test
    void returnsPagedLoansEnrichedWithBookData() {
        Pageable pageable = PageRequest.of(0, 10, Sort.by("loanDate").descending());
        Loan loan = loan(42L, 12L, 7L);
        when(loanRepository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(loan), pageable, 1));
        when(bookService.getBook(7L)).thenReturn(
                new BookInfo(7L, "Dune", "Frank Herbert", "ISBN-7", null, 10.0, 4, true, false));

        Page<LoanDetailsResponse> result = loanService.getAll(pageable);

        assertEquals(1, result.getTotalElements());
        assertEquals(42L, result.getContent().get(0).loan().id());
        assertEquals("Dune", result.getContent().get(0).book().title());
    }

    @Test
    void returnsPagedUserLoansEnrichedWithBookData() {
        Pageable pageable = PageRequest.of(0, 10, Sort.by("loanDate").descending().and(Sort.by("id").descending()));
        Loan loan = loan(42L, 12L, 7L);
        when(loanRepository.findByUserId(12L, pageable)).thenReturn(new PageImpl<>(List.of(loan), pageable, 1));
        when(bookService.getBook(7L)).thenReturn(
                new BookInfo(7L, "Dune", "Frank Herbert", "ISBN-7", null, 10.0, 4, true, false));

        Page<LoanDetailsResponse> result = loanService.getByUser(12L, pageable);

        assertEquals(1, result.getTotalElements());
        assertEquals(12L, result.getContent().get(0).loan().userId());
        assertEquals("Dune", result.getContent().get(0).book().title());
    }

    @Test
    void cachesGetByIdInvalidatesAfterCreateAndDoesNotCacheBorrowChecks() {
        ConcurrentMapCacheManager cacheManager = new ConcurrentMapCacheManager("loans");
        LoanServiceImpl cachedService = cachedService(cacheManager);
        when(loanRepository.findById(42L)).thenReturn(Optional.of(loan(42L, 12L, 7L)));

        LoanResponse first = cachedService.getById(42L);
        LoanResponse second = cachedService.getById(42L);

        assertEquals(first, second);
        verify(loanRepository, times(1)).findById(42L);

        when(idempotencyRepository.findByIdempotencyKey("cache-invalidation"))
                .thenReturn(Optional.empty());
        when(loanRepository.existsByUserIdAndItemsBookIdAndStatus(12L, 7L, LoanStatus.ONGOING))
                .thenReturn(false);
        when(loanRepository.countDistinctBooksByUserIdAndStatus(12L, LoanStatus.ONGOING))
                .thenReturn(0L);
        when(loanRepository.saveAndFlush(any(Loan.class))).thenAnswer(invocation -> {
            Loan saved = invocation.getArgument(0);
            saved.setId(43L);
            return saved;
        });
        when(bookService.getBook(7L)).thenReturn(book(7L));

        cachedService.create("cache-invalidation", new LoanRequest(12L, 7L, "user@example.com"));

        assertNull(cacheManager.getCache("loans").get("id:42"));
        when(loanRepository.existsByUserIdAndItemsBookId(12L, 7L)).thenReturn(true);
        cachedService.hasBorrowed(12L, 7L);
        cachedService.hasBorrowed(12L, 7L);
        verify(loanRepository, times(2)).existsByUserIdAndItemsBookId(12L, 7L);
    }

    @Test
    void cachedLoanPageCanBeSerializedForRedis() {
        LoanDetailsResponse response = new LoanDetailsResponse(
                new LoanResponse(42L, 12L, List.of(7L), LocalDate.now(),
                        LocalDate.now().plusDays(14), null, LoanStatus.ONGOING),
                List.of(book(7L)),
                false,
                null
        );

        byte[] serialized = new JdkSerializationRedisSerializer().serialize(
                new PageImpl<>(List.of(response), PageRequest.of(0, 10), 1));

        assertNotNull(serialized);
    }

    private LoanServiceImpl cachedService(ConcurrentMapCacheManager cacheManager) {
        CacheInterceptor interceptor = new CacheInterceptor();
        interceptor.setCacheOperationSource(new AnnotationCacheOperationSource());
        interceptor.setCacheResolver(new SimpleCacheResolver(cacheManager));
        interceptor.afterPropertiesSet();
        interceptor.afterSingletonsInstantiated();
        ProxyFactory proxyFactory = new ProxyFactory(loanService);
        proxyFactory.setProxyTargetClass(true);
        proxyFactory.addAdvice(interceptor);
        return (LoanServiceImpl) proxyFactory.getProxy();
    }

    private Loan loan(Long id, Long userId, Long bookId) {
        Loan loan = new Loan();
        loan.setId(id);
        loan.setUserId(userId);
        loan.setBookId(bookId);
        loan.setLoanDate(LocalDate.of(2026, 11, 2));
        loan.setExpectedReturnDate(LocalDate.of(2026, 11, 16));
        loan.setStatus(LoanStatus.ONGOING);
        return loan;
    }

    private BookInfo book(Long id) {
        return new BookInfo(id, "Book " + id, "Author", "ISBN-" + id,
                "Description", 10.0, 4, true, false);
    }
}