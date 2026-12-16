package com.benefitj.mybatisplus.entity.medicalevacuation;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * 报警阈值
 */
@NoArgsConstructor
@Data
@EqualsAndHashCode(callSuper = true)
@Entity(name = "ME_ALARM_CONFIG")
@Table(name = "ME_ALARM_CONFIG")
public class MeAlarmConfigEntity extends HsBaseModel {

  @Id
  private Integer zid;
  /**
   * 患者ID
   */
  @Column(name = "person_zid", columnDefinition = "varchar(32) not null comment '患者ID'")
  private String personZid;
  /**
   * 脉率最小值
   */
  @Column(name = "pulse_min", columnDefinition = "integer comment '脉率最小值'")
  private Integer pulseMin = 15;
  /**
   * 脉率最大值
   */
  @Column(name = "pulse_max", columnDefinition = "integer comment '脉率最大值'")
  private Integer pulseMax = 300;
  /**
   * 血氧最小值
   */
  @Column(name = "spo2_min", columnDefinition = "integer comment '血氧最小值'")
  private Integer spo2Min = 85;
  /**
   * 舒张压最小值
   */
  @Column(name = "diastolic_min", columnDefinition = "integer comment '舒张压最小值'")
  private Integer diastolicMin = 60;
  /**
   * 舒张压最大值
   */
  @Column(name = "diastolic_max", columnDefinition = "integer comment '舒张压最大值'")
  private Integer diastolicMax = 90;
  /**
   * 收缩压最小值
   */
  @Column(name = "systolic_min", columnDefinition = "integer comment '收缩压最小值'")
  private Integer systolicMin = 100;
  /**
   * 收缩压最大值
   */
  @Column(name = "systolic_max", columnDefinition = "integer comment '收缩压最大值'")
  private Integer systolicMax = 160;
  /**
   * 呼吸最小值
   */
  @Column(name = "breathe_min", columnDefinition = "integer comment '呼吸最小值'")
  private Integer breatheMin = 6;
  /**
   * 呼吸最大值
   */
  @Column(name = "breathe_max", columnDefinition = "integer comment '呼吸最大值'")
  private Integer breatheMax = 70;
  /**
   * 体温最小值，乘100
   */
  @Column(name = "temperature_min", columnDefinition = "integer comment '体温最小值，乘100'")
  private Integer temperatureMin = 3500;
  /**
   * 体温最大值，乘100
   */
  @Column(name = "temperature_max", columnDefinition = "integer comment '体温最大值，乘100'")
  private Integer temperatureMax = 4000;
  /**
   * 血红蛋白最小值
   */
  @Column(name = "hemoglobin_min", columnDefinition = "integer comment '血红蛋白最小值'")
  private Integer hemoglobinMin = 30;
  /**
   * 血红蛋白最大值
   */
  @Column(name = "hemoglobin_max", columnDefinition = "integer comment '血红蛋白最大值'")
  private Integer hemoglobinMax = 300;
  /**
   * 血糖最小值，乘100
   */
  @Column(name = "blood_glucose_min", columnDefinition = "integer comment '血糖最小值，乘100'")
  private Integer bloodGlucoseMin = 200;
  /**
   * 血糖最大值，乘100
   */
  @Column(name = "blood_glucose_max", columnDefinition = "integer comment '血糖最大值，乘100'")
  private Integer bloodGlucoseMax = 30000;

}
