package com.yash.banking_transaction_service;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
        "jwt.secret=test-secret-key-for-testing-purposes-only"
})
class BankingTransactionServiceApplicationTests {

    @Test
    void contextLoads() {
    }

}
