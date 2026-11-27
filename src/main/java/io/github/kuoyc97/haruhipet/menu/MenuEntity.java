package io.github.kuoyc97.haruhipet.menu;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** 選單節點的 REST 存取（載入、存檔、刪除）。欄位見 MenuBase。 */
@Entity
@Table(name = "menu")
public class MenuEntity extends MenuBase {}
