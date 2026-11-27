package io.github.kuoyc97.haruhipet.homevisit;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** 到府費率的 REST 存取（載入、存檔、停用）。欄位見 HomevisitBase。 */
@Entity
@Table(name = "homevisit")
public class HomevisitEntity extends HomevisitBase {}
