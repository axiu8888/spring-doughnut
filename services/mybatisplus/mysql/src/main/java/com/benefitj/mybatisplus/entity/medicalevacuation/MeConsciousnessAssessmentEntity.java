package com.benefitj.mybatisplus.entity.medicalevacuation;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * 伤员意识评估
 */
@NoArgsConstructor
@Data
@EqualsAndHashCode(callSuper = true)
@Entity(name = "ME_CONSCIOUSNESS_ASSESSMENT")
@Table(name = "ME_CONSCIOUSNESS_ASSESSMENT")
public class MeConsciousnessAssessmentEntity extends HsBaseModel {
  /**
   * 主键
   */
  @Id
  @Column(name = "zid")
  private Integer zid;
  /**
   * 患者ID
   */
  @Column(name = "person_zid", columnDefinition = "varchar(32) not null comment '患者ID'")
  private String personZid;

  /**
   * 睁眼反应
   */
  @Column(name = "open_eyes", columnDefinition = "varchar(255) comment '睁眼反应'")
  private String openEyes;
  /**
   * 睁眼反应
   */
  @Column(name = "open_eyes_score", columnDefinition = "integer comment '睁眼反应'")
  private Integer openEyesScore;
  /**
   * 语言反应
   */
  @Column(name = "language", columnDefinition = "varchar(255) comment '语言反应'")
  private String language;
  /**
   * 语言反应
   */
  @Column(name = "language_score", columnDefinition = "integer comment '语言反应得分'")
  private Integer languageScore;
  /**
   * 运动反应
   */
  @Column(name = "exercise", columnDefinition = "varchar(255) comment '运动反应'")
  private String exercise;
  /**
   * 运动反应
   */
  @Column(name = "exercise_score", columnDefinition = "integer comment '运动反应'")
  private Integer exerciseScore;
  /**
   * 总分
   */
  @Column(name = "total_score", columnDefinition = "integer comment '总分'")
  private Integer totalScore;
  /**
   * 急救人员
   */
  @Column(name = "first_aider", columnDefinition = "varchar(255) comment '急救人员'")
  private String firstAider;
  /**
   * 等级: 1-4
   */
  @Column(name = "level", columnDefinition = "integer comment '等级: 1-4'")
  private Integer level;

}
