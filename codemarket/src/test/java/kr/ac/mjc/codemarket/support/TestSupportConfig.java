package kr.ac.mjc.codemarket.support;

import java.time.Clock;
import kr.ac.mjc.codemarket.common.file.FileStorage;
import kr.ac.mjc.codemarket.common.file.repository.StoredFileRepository;
import kr.ac.mjc.codemarket.issue.service.IssueService;
import kr.ac.mjc.codemarket.market.repository.LicenseTierRepository;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import kr.ac.mjc.codemarket.market.service.SellerProductService;
import kr.ac.mjc.codemarket.order.service.OrderService;
import kr.ac.mjc.codemarket.outsourcing.repository.ChatRoomRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.QuoteRepository;
import kr.ac.mjc.codemarket.outsourcing.service.ChatRoomService;
import kr.ac.mjc.codemarket.outsourcing.service.ContractService;
import kr.ac.mjc.codemarket.outsourcing.service.OutsourcingRequestService;
import kr.ac.mjc.codemarket.outsourcing.service.QuoteItems;
import kr.ac.mjc.codemarket.outsourcing.service.QuoteService;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.core.task.SyncTaskExecutor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;

@TestConfiguration
public class TestSupportConfig {

    @Bean
    @Primary
    public MutableClock testClock() {
        return new MutableClock();
    }

    @Bean
    @Primary
    public FakeMailGateway fakeMailGateway() {
        return new FakeMailGateway();
    }

    @Bean
    @Primary
    public FakePaymentGateway fakePaymentGateway() {
        return new FakePaymentGateway();
    }

    /** ClaudeAiEstimator 대신 쓴다. 테스트는 실제 AI를 부르지 않는다. */
    @Bean
    @Primary
    public FakeAiEstimator fakeAiEstimator() {
        return new FakeAiEstimator();
    }

    /** @Async 메서드를 같은 스레드에서 실행해 테스트에서 바로 결과를 확인한다. */
    @Bean(name = "taskExecutor")
    public SyncTaskExecutor taskExecutor() {
        return new SyncTaskExecutor();
    }

    @Bean
    public DatabaseCleaner databaseCleaner(JdbcTemplate jdbc) {
        return new DatabaseCleaner(jdbc);
    }

    @Bean
    public TestUsers testUsers(UserRepository users, SellerProfileRepository sellers, PasswordEncoder encoder, Clock clock) {
        return new TestUsers(users, sellers, encoder, clock);
    }

    @Bean
    public TestProducts testProducts(ProductRepository products, LicenseTierRepository tiers, ProductVersionRepository versions,
            StoredFileRepository files, FileStorage storage, SellerProductService sellerProducts, Clock clock) {
        return new TestProducts(products, tiers, versions, files, storage, sellerProducts, clock);
    }

    @Bean
    public TestIssues testIssues(TestUsers testUsers, TestProducts testProducts, OrderService orders, IssueService issues) {
        return new TestIssues(testUsers, testProducts, orders, issues);
    }

    @Bean
    public TestOutsourcing testOutsourcing(ChatRoomService chatRooms, OutsourcingRequestService requests, QuoteService quoteService,
            ContractService contractService, ChatRoomRepository rooms, QuoteRepository quotes, ContractRepository contracts,
            QuoteItems quoteItems, TransactionTemplate tx, Clock clock) {
        return new TestOutsourcing(chatRooms, requests, quoteService, contractService, rooms, quotes, contracts, quoteItems, tx, clock);
    }
}
