package com.warehouse.masterdata.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 仓库档案保存请求：仅承载允许用户修改的字段。
 *
 * <p>与"直接接收整个 Warehouse 实体"相比，这里刻意不暴露系统字段——
 * 仓库编码（warehouseCode）、盘点冻结标记（activeStocktakeId）不由客户端修改，
 * 从源头避免请求体伪造这些字段破坏数据一致性。</p>
 */
@Data
public class WarehouseSaveRequest {

    /** 仓库ID，修改时必填 */
    private Long id;

    /** 仓库名称，必填 */
    @NotBlank(message = "仓库名称不能为空")
    private String warehouseName;

    /** 仓库地址，可为空（传 null 表示清空地址） */
    private String address;

    /** 仓库负责人ID，关联 sys_user.id；可为空表示未指定负责人 */
    private Long managerId;

    /** 状态：1 启用 / 0 停用；为 null 表示不修改（首版单仓库不建议停用） */
    private Integer status;
}
