package com.benefitj.mybatisplus.entity.medicalevacuation;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * 治疗记录
 */
@NoArgsConstructor
@Data
@EqualsAndHashCode(callSuper = true)
@Entity(name = "ME_ACOGRAPHY")
@Table(name = "ME_ACOGRAPHY")
public class MeAcographyEntity extends HsBaseModel {

  @Id
  @Column(name = "zid")
  private Integer zid;
  /**
   * 患者ID
   */
  @Column(name = "person_zid", columnDefinition = "varchar(32) comment '患者ID'")
  private String personZid;
  /**
   * 报警的信息ID
   */
  @Column(name = "alarm_zid", columnDefinition = "bigint comment '报警的信息ID'")
  private Long alarmZid;
  /**
   * 报警的详情
   */
  @Column(name = "alarm", columnDefinition = "varchar(255) comment '报警的详情'")
  private String alarm;
  /**
   * 处理方式：1为延迟报警，2为关闭报警
   */
  @Column(name = "type", columnDefinition = "varchar(50) comment '处理方式：1为延迟报警，2为关闭报警'")
  private String type;
  /**
   * 选项
   */
  @Column(name = "items", columnDefinition = "text comment '选项'")
  private String items;
  /**
   * 其他
   */
  @Column(name = "others", columnDefinition = "text comment '其他'")
  private String others;

}
