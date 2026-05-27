//package com.finance.agent.core.auth.config;
//
//import com.finance.agent.core.auth.model.*;
//import com.finance.agent.core.auth.service.AuthService;
//import jakarta.annotation.PostConstruct;
//import lombok.RequiredArgsConstructor;
//import lombok.extern.slf4j.Slf4j;
//import org.springframework.stereotype.Component;
//
//import java.math.BigDecimal;
//import java.util.Arrays;
//
///**
// * 权限初始化配置
// *
// * 初始化系统角色和默认权限
// */
//@Slf4j
//@Component
//@RequiredArgsConstructor
//public class AuthInitConfig {
//
//    private final AuthService authService;
//
//    @PostConstruct
//    public void init() {
//        log.info("初始化权限系统...");
//
//        // 初始化角色
//        initRoles();
//
//        // 初始化默认用户（开发环境）
//        initDefaultUsers();
//
//        log.info("权限系统初始化完成");
//    }
//
//    /**
//     * 初始化角色
//     */
//    private void initRoles() {
//        // ==================== 财务会计角色 ====================
//        Role accountantRole = Role.builder()
//                .roleCode("ACCOUNTANT")
//                .roleName("财务会计")
//                .description("负责日常账务处理")
//                .type(Role.RoleType.FUNCTIONAL)
//                .dataScope(DataScope.department("default"))
//                .amountLimit(AmountLimit.builder()
//                        .singleTransactionLimit(new BigDecimal("100000"))
//                        .dailyLimit(new BigDecimal("500000"))
//                        .voucherAmountLimit(new BigDecimal("100000"))
//                        .approvalThreshold(new BigDecimal("50000"))
//                        .build())
//                .permissions(Arrays.asList(
//                        Permission.builder().code(Permission.AGENT_VOUCHER).name("凭证Agent").build(),
//                        Permission.builder().code(Permission.AGENT_QUERY).name("查询Agent").build(),
//                        Permission.builder().code(Permission.SKILL_VOUCHER_CREATE).name("凭证生成").build(),
//                        Permission.builder().code(Permission.TOOL_QUERY_BALANCE).name("余额查询").build(),
//                        Permission.builder().code(Permission.TOOL_GENERATE_VOUCHER).name("凭证生成").build(),
//                        Permission.builder().code(Permission.DATA_VOUCHER_VIEW).name("凭证查看").build(),
//                        Permission.builder().code(Permission.DATA_VOUCHER_EDIT).name("凭证编辑").build()
//                ))
//                .build();
//        authService.registerRole(accountantRole);
//
//        // ==================== 财务主管角色 ====================
//        Role supervisorRole = Role.builder()
//                .roleCode("FINANCE_SUPERVISOR")
//                .roleName("财务主管")
//                .description("财务部门主管，可审批凭证")
//                .type(Role.RoleType.ADMINISTRATIVE)
//                .dataScope(DataScope.department("default"))
//                .amountLimit(AmountLimit.builder()
//                        .singleTransactionLimit(new BigDecimal("500000"))
//                        .dailyLimit(new BigDecimal("2000000"))
//                        .voucherAmountLimit(new BigDecimal("500000"))
//                        .approvalLimit(new BigDecimal("300000"))
//                        .approvalThreshold(new BigDecimal("100000"))
//                        .build())
//                .permissions(Arrays.asList(
//                        Permission.builder().code(Permission.AGENT_VOUCHER).name("凭证Agent").build(),
//                        Permission.builder().code(Permission.AGENT_QUERY).name("查询Agent").build(),
//                        Permission.builder().code(Permission.AGENT_REPORT).name("报表Agent").build(),
//                        Permission.builder().code(Permission.AGENT_AUDIT).name("审计Agent").build(),
//                        Permission.builder().code(Permission.SKILL_VOUCHER_CREATE).name("凭证生成").build(),
//                        Permission.builder().code(Permission.SKILL_VOUCHER_AUDIT).name("凭证审核").build(),
//                        Permission.builder().code(Permission.SKILL_REPORT_GENERATE).name("报表生成").build(),
//                        Permission.builder().code(Permission.DATA_VOUCHER_VIEW).name("凭证查看").build(),
//                        Permission.builder().code(Permission.DATA_VOUCHER_EDIT).name("凭证编辑").build(),
//                        Permission.builder().code(Permission.DATA_ACCOUNT_VIEW).name("科目查看").build()
//                ))
//                .build();
//        authService.registerRole(supervisorRole);
//
//        // ==================== 财务总监角色 ====================
//        Role cfoRole = Role.builder()
//                .roleCode("CFO")
//                .roleName("财务总监")
//                .description("财务总监，拥有财务全权")
//                .type(Role.RoleType.ADMINISTRATIVE)
//                .dataScope(DataScope.all())
//                .amountLimit(AmountLimit.unlimited())
//                .permissions(Arrays.asList(
//                        Permission.builder().code(Permission.AGENT_VOUCHER).name("凭证Agent").build(),
//                        Permission.builder().code(Permission.AGENT_QUERY).name("查询Agent").build(),
//                        Permission.builder().code(Permission.AGENT_REPORT).name("报表Agent").build(),
//                        Permission.builder().code(Permission.AGENT_AUDIT).name("审计Agent").build(),
//                        Permission.builder().code(Permission.AGENT_TAX).name("税务Agent").build(),
//                        Permission.builder().code(Permission.SKILL_VOUCHER_CREATE).name("凭证生成").build(),
//                        Permission.builder().code(Permission.SKILL_VOUCHER_DELETE).name("凭证删除").build(),
//                        Permission.builder().code(Permission.SKILL_VOUCHER_AUDIT).name("凭证审核").build(),
//                        Permission.builder().code(Permission.SKILL_REPORT_GENERATE).name("报表生成").build(),
//                        Permission.builder().code(Permission.SKILL_TAX_CALCULATE).name("税务计算").build(),
//                        Permission.builder().code(Permission.DATA_VOUCHER_VIEW).name("凭证查看").build(),
//                        Permission.builder().code(Permission.DATA_VOUCHER_EDIT).name("凭证编辑").build(),
//                        Permission.builder().code(Permission.DATA_ACCOUNT_VIEW).name("科目查看").build(),
//                        Permission.builder().code(Permission.DATA_ACCOUNT_EDIT).name("科目编辑").build()
//                ))
//                .build();
//        authService.registerRole(cfoRole);
//
//        // ==================== 系统管理员角色 ====================
//        Role adminRole = Role.builder()
//                .roleCode("ADMIN")
//                .roleName("系统管理员")
//                .description("系统管理员，拥有所有权限")
//                .type(Role.RoleType.ADMINISTRATIVE)
//                .dataScope(DataScope.all())
//                .amountLimit(AmountLimit.unlimited())
//                .permissions(Arrays.asList(
//                        Permission.builder().code(Permission.ADMIN_USER_MANAGE).name("用户管理").build(),
//                        Permission.builder().code(Permission.ADMIN_ROLE_MANAGE).name("角色管理").build(),
//                        Permission.builder().code(Permission.ADMIN_SYSTEM_CONFIG).name("系统配置").build()
//                ))
//                .builtIn(true)
//                .build();
//        authService.registerRole(adminRole);
//
//        // ==================== 只读用户角色 ====================
//        Role viewerRole = Role.builder()
//                .roleCode("VIEWER")
//                .roleName("只读用户")
//                .description("仅可查看数据，不可操作")
//                .type(Role.RoleType.FUNCTIONAL)
//                .dataScope(DataScope.builder()
//                        .type(DataScope.ScopeType.DEPARTMENT)
//                        .readOnly(true)
//                        .build())
//                .amountLimit(AmountLimit.builder()
//                        .singleTransactionLimit(BigDecimal.ZERO)
//                        .dailyLimit(BigDecimal.ZERO)
//                        .build())
//                .permissions(Arrays.asList(
//                        Permission.builder().code(Permission.AGENT_QUERY).name("查询Agent").build(),
//                        Permission.builder().code(Permission.TOOL_QUERY_BALANCE).name("余额查询").build(),
//                        Permission.builder().code(Permission.DATA_VOUCHER_VIEW).name("凭证查看").build(),
//                        Permission.builder().code(Permission.DATA_ACCOUNT_VIEW).name("科目查看").build()
//                ))
//                .build();
//        authService.registerRole(viewerRole);
//    }
//
//    /**
//     * 初始化默认用户
//     */
//    private void initDefaultUsers() {
//        // 管理员用户
//        User admin = User.builder()
//                .userId("admin")
//                .username("admin")
//                .displayName("管理员")
//                .level(User.UserLevel.ADMIN)
//                .status(User.UserStatus.ACTIVE)
//                .build();
//        authService.registerUser(admin);
//        authService.assignRole("admin", "ADMIN");
//
//        // 会计用户
//        User accountant = User.builder()
//                .userId("accountant")
//                .username("zhangsan")
//                .displayName("张三")
//                .departmentId("finance")
//                .departmentName("财务部")
//                .level(User.UserLevel.NORMAL)
//                .status(User.UserStatus.ACTIVE)
//                .build();
//        authService.registerUser(accountant);
//        authService.assignRole("accountant", "ACCOUNTANT");
//
//        // 主管用户
//        User supervisor = User.builder()
//                .userId("supervisor")
//                .username("lisi")
//                .displayName("李四")
//                .departmentId("finance")
//                .departmentName("财务部")
//                .level(User.UserLevel.SUPERVISOR)
//                .status(User.UserStatus.ACTIVE)
//                .build();
//        authService.registerUser(supervisor);
//        authService.assignRole("supervisor", "FINANCE_SUPERVISOR");
//
//        // 财务总监用户
//        User cfo = User.builder()
//                .userId("cfo")
//                .username("wangwu")
//                .displayName("王五")
//                .departmentId("finance")
//                .departmentName("财务部")
//                .level(User.UserLevel.CFO)
//                .status(User.UserStatus.ACTIVE)
//                .build();
//        authService.registerUser(cfo);
//        authService.assignRole("cfo", "CFO");
//
//        log.info("初始化默认用户完成");
//    }
//}
