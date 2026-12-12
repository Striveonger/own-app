package com.striveonger.app.entity;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.Table;
import com.striveonger.common.db.entity.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * @author Mr.Lee
 * @since 2026-06-11
 */
@Schema(name = "账单对象", description = "账单表")
@Table("t_bill")
public class BillEntity extends BaseEntity {

    @Schema(name = "主键")
    @Id
    private Long id;

    @Schema(name = "付款方账户ID")
    private String fromAccount;

    @Schema(name = "收款方账户ID")
    private String toAccount;

    @Schema(name = "转账金额（单位：分）")
    private Long amount;

    @Schema(name = "状态：0-处理中, 1-成功, 2-失败")
    private Integer status;

    @Schema(name = "备注")
    private String remark;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getFromAccount() {
        return fromAccount;
    }

    public void setFromAccount(String fromAccount) {
        this.fromAccount = fromAccount;
    }

    public String getToAccount() {
        return toAccount;
    }

    public void setToAccount(String toAccount) {
        this.toAccount = toAccount;
    }

    public Long getAmount() {
        return amount;
    }

    public void setAmount(Long amount) {
        this.amount = amount;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }
}
