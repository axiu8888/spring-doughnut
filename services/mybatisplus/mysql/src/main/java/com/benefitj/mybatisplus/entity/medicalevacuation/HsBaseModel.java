package com.benefitj.mybatisplus.entity.medicalevacuation;

import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import java.util.Date;

/**
 * 公共字段
 */
@NoArgsConstructor
@Data
@EqualsAndHashCode(callSuper = true)
@MappedSuperclass
public class HsBaseModel extends BaseModel {

  /**
   * 创建时间
   */
  @JsonIgnore
  @JSONField(serialize = false)
  @Column(name = "create_time", columnDefinition = "datetime comment '创建时间'")
  private Date createTime;
  /**
   * 修改时间
   */
  @JsonIgnore
  @JSONField(serialize = false)
  @Column(name = "update_time", columnDefinition = "datetime comment '修改时间'")
  private Date updateTime;

}
