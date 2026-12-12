package com.striveonger.app.service;


import com.striveonger.app.AppLaunch;
import com.striveonger.common.core.thread.ThreadKit;
import com.striveonger.common.leaf.core.FitIDGen;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;


@SpringBootTest(classes = {AppLaunch.class})
@ActiveProfiles("test")
public class TransferServiceTest {

    private final Logger log = LoggerFactory.getLogger(TransferServiceTest.class);

    @Resource
    private TransferService service;

    @Resource
    private FitIDGen fit;

    @Test
    public void testTransfer() {
        log.info("test transfer");
        Thread thread1 = ThreadKit.run(() -> service.transfer("A", "B", 100L));
        // Thread thread2 = ThreadKit.run(() -> service.transfer("B", "A", 100L));
        ThreadKit.join(thread1);
        // ThreadKit.join(thread2);

        for (int i = 0; i < 100; i++) {
            ThreadKit.run(() -> {
                long id = fit.next(null).getId();
                log.info("id: {}", id);
            });
            ThreadKit.sleep(10);
        }
    }

}