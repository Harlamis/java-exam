package com.harlamis.model;

// 📝 Для екзамену: чому @Enumerated(EnumType.STRING), а не ORDINAL?
//   ORDINAL зберігає в БД номер константи (FREE=0, PRO=1, PREMIUM=2). Якщо хтось вставить BASIC між FREE і PRO,
//   усі наявні PRO в БД (1) «перетворяться» на BASIC. STRING зберігає "PRO" і переживає зміну порядку.
public enum SubscriptionTier {
    FREE,
    PRO,
    PREMIUM,
}
