package com.benefitj.mybatisplus.entity.medicalevacuation;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * 伤情完善
 */
@NoArgsConstructor
@Data
@EqualsAndHashCode(callSuper = true)
@Entity(name = "ME_INJURY")
@Table(name = "ME_INJURY")
public class MeInjuryEntity extends HsBaseModel {

  @Id
  @Column(name = "zid")
  private Integer zid;
  /**
   * 患者ID
   */
  @Column(name = "person_zid", columnDefinition = "varchar(32) comment '患者ID'")
  private String personZid;
  /**
   * 伤部
   */
  @Column(name = "parts", columnDefinition = "text comment '伤部'")
  private String parts;
  /**
   * 伤类
   */
  @Column(name = "types", columnDefinition = "text comment '伤类'")
  private String types;
  /**
   * 伤情
   */
  @Column(name = "conditions", columnDefinition = "text comment '伤情'")
  private String conditions;

}
