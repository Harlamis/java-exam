# T3-7. Покриття коду: JaCoCo

[← до списку кроків](README.md) · попередній: [T3-6](T3-6-datajpa-slice.md) · теорія: [§11 покриття](topic-intro.md#11-покриття-і-jacoco-питання-11)

Файл: [pom.xml](../../pom.xml) (мітка `TODO [T3-7]`)

## Ідея

Підключити JaCoCo, побудувати звіт, навчитися його читати і на власному проєкті побачити, чому відсоток покриття
не дорівнює якості тестів (Питання 11).

## Частина A. Плагін

JaCoCo працює як **Java-агент**: під час запуску тестів він чіпляється до JVM і позначає виконаний байт-код.
Потрібні дві цілі (goals) плагіна:

| Goal | Фаза Maven | Що робить |
|---|---|---|
| `prepare-agent` | до тестів | записує у властивість Maven `argLine` рядок `-javaagent:…jacocoagent.jar=destfile=target/jacoco.exec` |
| `report` | після тестів (`test`) | читає `target/jacoco.exec` і будує HTML у `target/site/jacoco/` |

Додайте плагін у `<build><plugins>`:

```xml
<plugin>
    <groupId>org.jacoco</groupId>
    <artifactId>jacoco-maven-plugin</artifactId>
    <version>0.8.14</version>
    <executions>
        <execution>
            <id>prepare-agent</id>
            <goals>
                <goal>prepare-agent</goal>
            </goals>
        </execution>
        <execution>
            <id>report</id>
            <phase>test</phase>
            <goals>
                <goal>report</goal>
            </goals>
        </execution>
    </executions>
</plugin>
```

- `<version>` обов'язкова: `spring-boot-starter-parent` версією JaCoCo не керує. Вам потрібна 0.8.14 або новіша,
  бо старіші не розуміють байт-код Java 25, на якій у вас запускаються тести.
- `<execution>` = «запусти цей goal». `<id>` — довільна назва; `<phase>` — до якої фази життєвого циклу прив'язати.
  У `prepare-agent` фаза вже задана за замовчуванням (`initialize`), тому її не вказуємо.

## Частина B. Пастка з `argLine`

Запустіть `.\mvnw test` і відкрийте `target/site/jacoco/index.html`. Найімовірніше, звіту **немає**, а в лозі буде:

```
Skipping JaCoCo execution due to missing execution data file.
```

Причина — ваш рядок із T3-6:

```xml
<argLine>-Duser.timezone=UTC</argLine>
```

JaCoCo поклав свій `-javaagent:…` у властивість `argLine`, а ви в конфігурації Surefire задали `argLine` **явно**
й тим самим його перезаписали. Агент не підключився, даних немає.

Виправлення — включити значення властивості у свій рядок:

```xml
<argLine>@{argLine} -Duser.timezone=UTC</argLine>
```

`@{argLine}` — «пізня» підстановка Surefire: значення береться в момент запуску тестів, коли JaCoCo вже його записав.
Звичне `${argLine}` Maven підставив би на початку збірки, коли властивість ще порожня.

Перевірка: `.\mvnw test` → з'явився `target/site/jacoco/index.html`. Відкрийте його в браузері.

## Частина C. Читаємо звіт

Звіт ієрархічний: пакет → клас → метод → код із підсвіткою.

| Стовпець | Значення |
|---|---|
| Missed Instructions / Cov. | покриття за інструкціями байт-коду |
| Missed Branches / Cov. | покриття гілок: `if`, `? :`, `&&`, `||`, `switch` |
| Cxty | цикломатична складність (кількість незалежних шляхів) |
| Lines, Methods, Classes | пропущено / всього |

У коді: 🟩 зелений рядок — виконано; 🟥 червоний — ні; 🟨 жовтий — виконано, але не всі гілки.
Ромб на полях показує гілки; наведіть мишу: «1 of 4 branches missed».

**Завдання:** знайдіть `OrderService.findAccessibleOrder`. Рядок `if (isOwner || user.isAdmin())` зелений чи жовтий?
Якщо жовтий, якого шляху тести не проходять? Заодно гляньте на клас зі 100% покриттям, для якого ви не писали
жодного тесту (DTO): покриття там «побічне», від чужих тестів.

## Частина D. Експеримент «покриття без перевірок»

Це найпереконливіший аргумент для Питання 11, і його варто зробити руками.

1. Запишіть поточне покриття `OrderService`.
2. В `OrderServiceTest` тимчасово закоментуйте всі `assertThat(...)` в тесті власного замовлення. Тест лишиться зеленим.
3. `.\mvnw test`, оновіть звіт. Покриття те саме.
4. Поверніть назад (`Ctrl+Z`).

Висновок сформулюйте одним реченням.

## Частина E. Поріг покриття в збірці (без завдання, прочитати)

Третій goal — `check`: ламає збірку, якщо покриття нижче заданого. Це ще один `<execution>`:

```xml
<execution>
    <id>check</id>
    <phase>verify</phase>
    <goals>
        <goal>check</goal>
    </goals>
    <configuration>
        <rules>
            <rule>
                <element>BUNDLE</element>
                <limits>
                    <limit>
                        <counter>LINE</counter>
                        <value>COVEREDRATIO</value>
                        <minimum>0.60</minimum>
                    </limit>
                </limits>
            </rule>
        </rules>
    </configuration>
</execution>
```

| Параметр | Значення |
|---|---|
| `element` | для чого рахувати: `BUNDLE` (увесь проєкт), `PACKAGE`, `CLASS`, `METHOD` |
| `counter` | що рахувати: `LINE`, `BRANCH`, `INSTRUCTION`, `METHOD`, `CLASS`, `COMPLEXITY` |
| `value` | `COVEREDRATIO` (частка покритого, 0…1) або `MISSEDCOUNT` (скільки дозволено пропустити) |
| `minimum` | поріг для ratio: `0.60` = 60% |

`check` прив'язано до фази `verify`, тому `.\mvnw test` його не запускає, а `.\mvnw verify` запускає.

Якщо покриття нижче порога, збірка падає з `Coverage checks have not been met`. Те, що тестувати безглуздо
(клас із `main`, DTO), виключають через `<excludes>` у `<configuration>` самого плагіна; шляхи пишуться до
`.class`-файлів через `/`: `com/harlamis/dto/**`.

## Самоперевірка

- `target/site/jacoco/index.html` існує й оновлюється після `.\mvnw test`.
- У вас є висновок частини D.

## 📝 Для екзамену (Питання 11)

Готова відповідь із власного досвіду:

1. *«Ні, не гарантує. Покриття показує, який код виконався під час тестів, а не що його поведінку перевірено.»*
2. *«Я це перевіряв: закоментував усі перевірки в тестах сервісу — покриття не змінилося, а зламаний код проходив.»* (частина D)
3. *«Корисний зворотний бік: непокрита гілка — це факт. У звіті я дивлюся на жовті й червоні рядки в бізнес-логіці.»* (частина C, п.1)
4. *«Загальний відсоток розмивають DTO і конфігурація, тому я їх виключаю й окремо дивлюся branch coverage сервісів.»* (частина E)
5. *«Якість самих перевірок міряє mutation testing (PIT). Ще дивлюся, чи є тести на авторизацію та граничні значення,
   чи вони стабільні, і вимагаю покриття нового коду в pull request замість глобальних 90%.»*
6. *«Поріг у збірці корисний як запобіжник від "нуль тестів", але не як мета.»*
