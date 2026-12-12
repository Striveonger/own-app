package com.striveonger.app.config;

import com.striveonger.common.config.content.ConfigContent;
import com.striveonger.common.core.exception.OwnException;

import java.util.Objects;

/**
 * 地图开放平台密钥配置(存储于 t_config, 通过 own-config 读写)
 *
 * @author Mr.Lee
 * @since 2026-11-29 14:24
 */
public class MapKeyConfig implements ConfigContent {

    /**
     * 逻辑类型名(注册到 ConfigTypeRegistry, 全局唯一)
     */
    public static final String TYPE = "MAP_KEY";

    /**
     * 配置 key(全局唯一, 单例配置固定为类型名)
     */
    public static final String KEY = "MAP_KEY";

    /**
     * 地图开放平台 AppKey
     */
    private String appKey;

    /**
     * 地图开放平台 SecretKey
     */
    private String secretKey;

    /**
     * 必须提供 public 无参构造: ServiceLoader 注册与 Jackson 反序列化均依赖
     */
    public MapKeyConfig() {
    }

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    public String key() {
        return KEY;
    }

    /**
     * 追加密钥非空校验(基础校验由接口默认实现完成)
     */
    @Override
    public void validate() {
        ConfigContent.super.validate();
        if (Objects.isNull(appKey) || appKey.isBlank()) {
            throw OwnException.of("MAP_KEY 配置 appKey 不能为空");
        }
        if (Objects.isNull(secretKey) || secretKey.isBlank()) {
            throw OwnException.of("MAP_KEY 配置 secretKey 不能为空");
        }
    }

    public String getAppKey() {
        return appKey;
    }

    public void setAppKey(String appKey) {
        this.appKey = appKey;
    }

    public String getSecretKey() {
        return secretKey;
    }

    public void setSecretKey(String secretKey) {
        this.secretKey = secretKey;
    }
}
