package com.striveonger.app.web.controller;

import com.striveonger.common.mocap.service.MocapService;
import com.striveonger.common.mocap.web.controller.MocapController;
import org.springframework.web.bind.annotation.RestController;

/**
 * own-mocap 0.1.3 的控制器 bean 未带 MVC 注解, 由此子类注册其查询映射。
 */
@RestController
public class MocapRestController extends MocapController {

    public MocapRestController(MocapService service) {
        super(service);
    }
}
