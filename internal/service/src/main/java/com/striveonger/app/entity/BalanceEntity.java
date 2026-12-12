package com.striveonger.app.entity;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.Table;
import com.striveonger.common.db.entity.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * @author Mr.Lee
 * @since 2026-06-11
 */
@Schema(name = "余额对象", description = "余额表")
@Table("t_balance")
public class BalanceEntity extends BaseEntity {

    @Schema(name = "主键")
    @Id
    private Long id;

    @Schema(name = "账户ID")
    private String accountId;

    @Schema(name = "当前余额（单位：分）")
    private Long balance;

    @Schema(name = "乐观锁版本号")
    private Integer version;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getAccountId() {
        return accountId;
    }

    public void setAccountId(String accountId) {
        this.accountId = accountId;
    }

    public Long getBalance() {
        return balance;
    }

    public void setBalance(Long balance) {
        this.balance = balance;
    }

    public Integer getVersion() {
        return version;
    }

    public void setVersion(Integer version) {
        this.version = version;
    }
}
