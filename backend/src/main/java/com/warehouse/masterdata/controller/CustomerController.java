package com.warehouse.masterdata.controller;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.warehouse.common.BusinessException;
import com.warehouse.common.PageResult;
import com.warehouse.common.Result;
import com.warehouse.masterdata.entity.Customer;
import com.warehouse.masterdata.mapper.CustomerMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 客户管理：维护客户档案，供销售单选择客户。
 * URL 前缀 /api/masterdata/customer；增删改与分页需 masterdata:customer（客户管理）权限，
 * 下拉列表放宽为客户管理或销售权限。
 */
@RestController
@RequestMapping("/api/masterdata/customer")
@RequiredArgsConstructor
public class CustomerController {

    private final CustomerMapper customerMapper;

    /**
     * 分页查询客户档案，支持按编码/名称/联系人模糊搜索。
     * 需要 masterdata:customer（客户管理）权限。
     *
     * @param pageNum  页码，从 1 开始
     * @param pageSize 每页条数
     * @param keyword  可选，匹配编码、名称或联系人
     * @return 客户分页结果
     */
    @GetMapping("/page")
    @PreAuthorize("hasAuthority('masterdata:customer')")
    public Result<PageResult<Customer>> page(@RequestParam(defaultValue = "1") long pageNum,
                                             @RequestParam(defaultValue = "10") long pageSize,
                                             @RequestParam(required = false) String keyword) {
        Page<Customer> page = customerMapper.selectPage(new Page<>(pageNum, pageSize),
                Wrappers.<Customer>lambdaQuery()
                        .and(StringUtils.hasText(keyword), w -> w
                                .like(Customer::getCustomerCode, keyword)
                                .or().like(Customer::getCustomerName, keyword)
                                .or().like(Customer::getContactName, keyword))
                        .orderByDesc(Customer::getId));
        return Result.ok(PageResult.of(page));
    }

    /**
     * 返回全部启用客户，供销售开单时下拉选择客户。
     * 需要客户管理或销售权限。
     *
     * @return 启用客户列表（按编码排序）
     */
    @GetMapping("/list")
    @PreAuthorize("hasAnyAuthority('masterdata:customer','sales')")
    public Result<List<Customer>> list() {
        return Result.ok(customerMapper.selectList(
                Wrappers.<Customer>lambdaQuery().eq(Customer::getStatus, 1)
                        .orderByAsc(Customer::getCustomerCode)));
    }

    /**
     * 新增客户；编码必须唯一，状态缺省为启用（status=1）。
     * 需要 masterdata:customer（客户管理）权限。
     *
     * @param customer 客户信息（编码、名称、联系人等）
     */
    @PostMapping
    @PreAuthorize("hasAuthority('masterdata:customer')")
    public Result<Void> add(@RequestBody Customer customer) {
        if (customerMapper.selectCount(Wrappers.<Customer>lambdaQuery()
                .eq(Customer::getCustomerCode, customer.getCustomerCode())) > 0) {
            throw new BusinessException("客户编码已存在");
        }
        if (customer.getStatus() == null) {
            customer.setStatus(1);
        }
        customerMapper.insert(customer);
        return Result.ok();
    }

    /**
     * 修改客户档案信息。
     * 需要 masterdata:customer（客户管理）权限。
     *
     * @param customer 客户信息，id 必填
     */
    @PutMapping
    @PreAuthorize("hasAuthority('masterdata:customer')")
    public Result<Void> update(@RequestBody Customer customer) {
        if (customer.getId() == null) {
            throw new BusinessException("缺少客户 ID");
        }
        customerMapper.updateById(customer);
        return Result.ok();
    }

    /**
     * 停用客户（status 置 0）而非物理删除，保留历史销售单的客户引用。
     * 需要 masterdata:customer（客户管理）权限。
     *
     * @param id 待停用客户ID
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('masterdata:customer')")
    public Result<Void> delete(@PathVariable Long id) {
        Customer customer = customerMapper.selectById(id);
        if (customer == null) {
            throw new BusinessException("客户不存在");
        }
        customer.setStatus(0);
        customerMapper.updateById(customer);
        return Result.ok();
    }
}
