package com.harlamis.model;

import jakarta.persistence.*;
import lombok.*;

// 📝 Для екзамену (Питання 5): тариф зберігається тут, у БД застосунку, а не в Keycloak, бо:
//   1) Keycloak відповідає за ідентичність (хто ти), а тариф — це доменні дані (що тобі можна в нашому продукті);
//   2) у JWT claim застаріває: користувач оплатив PRO, а токен до оновлення ще каже FREE;
//   3) по БД можна робити SQL-запити, join'и, звіти, фонові обробки.
@Entity
@Table(name = "user_profiles")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Getter
@Setter
public class UserProfile {
    @Id
    @Column(length = 36)
    private String userId;

    // 📝 Пастка Lombok: "= FREE" спрацьовує з no-arg конструктором, а @AllArgsConstructor (і @Builder без @Builder.Default)
    //   його ігнорує, бо значення приходить параметром.
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SubscriptionTier subscriptionTier = SubscriptionTier.FREE;
}
