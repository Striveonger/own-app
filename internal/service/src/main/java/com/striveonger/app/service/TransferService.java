package com.striveonger.app.service;

import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.update.UpdateChain;
import com.mybatisflex.spring.service.impl.ServiceImpl;
import com.striveonger.app.entity.BalanceEntity;
import com.striveonger.app.entity.BillEntity;
import com.striveonger.app.mapper.BalanceMapper;
import com.striveonger.app.mapper.BillMapper;
import com.striveonger.common.core.exception.OwnException;
import com.striveonger.common.core.thread.ThreadKit;
import com.striveonger.common.leaf.core.FitIDGen;
import jakarta.annotation.Resource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import static com.striveonger.app.entity.table.BalanceEntityTableDef.BALANCE_ENTITY;

/**
 * 转账服务
 *
 * @author Mr.Lee
 * @since 2026-06-11
 */
@Service
public class TransferService extends ServiceImpl<BillMapper, BillEntity> {

    private final Logger log = LoggerFactory.getLogger(TransferService.class);

    /**
     * 余额Mapper
     */
    @Resource
    private BalanceMapper balanceMapper;

    /**
     * 转账单Mapper
     */
    @Resource
    private BillMapper billMapper;

    @Resource
    private FitIDGen fit;

    /**
     * 转账（A 扣款，B 入账，同一事务）
     *
     * @param fromAccount 付款方账户ID
     * @param toAccount   收款方账户ID
     * @param amount      转账金额（单位：分）
     */
    @Transactional(propagation = Propagation.REQUIRED,
            rollbackFor = OwnException.class,
            isolation = Isolation.REPEATABLE_READ,
            timeout = 10

    )
    public void transfer(String fromAccount, String toAccount, Long amount) {
        // 1. 查询付款方余额
        BalanceEntity fromBalance = balanceMapper.selectOneByQuery(QueryWrapper.create().where(BALANCE_ENTITY.ACCOUNT_ID.eq(fromAccount)));
        if (fromBalance == null) {
            throw new OwnException("付款账户不存在: " + fromAccount);
        }

        if (fromBalance.getBalance() < amount) {
            throw new OwnException("余额不足，当前余额: " + fromBalance.getBalance() + " 分");
        }

        // 2. 查询收款方余额
        BalanceEntity toBalance = balanceMapper.selectOneByQuery(QueryWrapper.create().where(BALANCE_ENTITY.ACCOUNT_ID.eq(toAccount)));
        if (toBalance == null) {
            throw new OwnException("收款账户不存在: " + toAccount);
        }

        // 线程阻塞，模拟转账过程
        ThreadKit.sleep(100);

        // 3. A 扣款（乐观锁：WHERE version = 旧值）
        boolean fromUpdateSuccess = UpdateChain.of(BalanceEntity.class)
                .set(BALANCE_ENTITY.BALANCE, fromBalance.getBalance() - amount)
                .set(BALANCE_ENTITY.VERSION, fromBalance.getVersion() + 1)
                .where(BALANCE_ENTITY.ID.eq(fromBalance.getId()))
                .and(BALANCE_ENTITY.VERSION.eq(fromBalance.getVersion()))
                .update();
        if (!fromUpdateSuccess) {
            throw new IllegalStateException("付款方余额更新失败（并发冲突），请重试");
        }

        // 线程阻塞，模拟转账过程
        ThreadKit.sleep(120);

        // 4. B 入账
        boolean toUpdateSuccess = UpdateChain.of(BalanceEntity.class)
                .set(BALANCE_ENTITY.BALANCE, toBalance.getBalance() + amount)
                .set(BALANCE_ENTITY.VERSION, toBalance.getVersion() + 1)
                .where(BALANCE_ENTITY.ID.eq(toBalance.getId()))
                .and(BALANCE_ENTITY.VERSION.eq(toBalance.getVersion()))
                .update();
        if (!toUpdateSuccess) {
            throw new IllegalStateException("收款方余额更新失败（并发冲突），请重试");
        }

        // 5. 记录账单
        BillEntity bill = new BillEntity();
        bill.setId(fit.next(FitIDGen.DEFAULT_TAG).getId());
        bill.setFromAccount(fromAccount);
        bill.setToAccount(toAccount);
        bill.setAmount(amount);
        bill.setStatus(1);
        billMapper.insert(bill);

        log.info("转账成功: {} -> {}, amount={} 分, bill_id={}", fromAccount, toAccount, amount, bill.getId());
    }
}
