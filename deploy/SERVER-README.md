# Serverga joylashtirish

Bu paket ishga tushadigan Spring Boot JAR, Linux xizmat fayli va sozlama namunasini o'z ichiga oladi.
Serverda **Java 21 yoki undan yuqori** bo'lsin. Maven, alohida veb-server va ochiq port kerak emas.
Telegram API bilan tashqi HTTPS ulanishi kerak. Linux xizmat fayli systemd ishlatadigan serverlar uchun.

## 1. Bitta bot nusxasi

Serverda ishga tushirishdan oldin Windowsdagi botni `Stop-Bot.ps1` bilan to'xtating.
Bir token bilan ikkita polling jarayoni parallel ishlamasin.

## 2. Paketni serverga yuborish

ZIPni serverga yuklab, alohida papkaga oching. Misollar shu ochilgan papkadan bajariladi.
Ixtiyoriy yaxlitlik tekshiruvi: `sha256sum -c SHA256SUMS`.

## 3. Java va xizmat foydalanuvchisi

```bash
java -version
getent passwd korrupsiya-bot || sudo useradd --system --home-dir /opt/korrupsiya-bot --shell /usr/sbin/nologin korrupsiya-bot
sudo install -d -m 750 -o korrupsiya-bot -g korrupsiya-bot /opt/korrupsiya-bot
sudo install -d -m 700 -o korrupsiya-bot -g korrupsiya-bot /opt/korrupsiya-bot/data
sudo install -m 644 korrupsiya-bot.jar /opt/korrupsiya-bot/korrupsiya-bot.jar
sudo install -m 755 run.sh /opt/korrupsiya-bot/run.sh
```

## 4. Token va admin

Birinchi o'rnatishda:

```bash
sudo install -m 600 -o korrupsiya-bot -g korrupsiya-bot server.env.example /opt/korrupsiya-bot/server.env
sudo nano /opt/korrupsiya-bot/server.env
```

`BOT_TOKEN` ni haqiqiy token bilan almashtiring. Asosiy admin: `BOT_OWNER_ID=6804133156`.
Yangilash paytida mavjud server.env faylini almashtirmang.
Token JAR va ZIP ichiga kiritilmagan; mahalliy kompyuterdagi haqiqiy token sozlama faylida turadi.

## 5. Hozirgi bazani olib o'tish

Lokal bot to'xtatilgandan keyin `D:\JavaProject\korrupsiya-bot\data\korrupsiya.mv.db` faylini
serverdagi `/opt/korrupsiya-bot/data/` ga alohida nusxalang. Serverdagi xizmat ham bu paytda to'xtatilgan bo'lsin.
Bu fayl adminlar, arizalar va Telegram update holatini saqlaydi.

```bash
sudo chown -R korrupsiya-bot:korrupsiya-bot /opt/korrupsiya-bot/data
sudo chmod 700 /opt/korrupsiya-bot/data
sudo chmod 600 /opt/korrupsiya-bot/data/korrupsiya.mv.db
```

Bazani olib o'tmasangiz, server yangi bo'sh baza yaratadi va birinchi adminni BOT_OWNER_ID orqali belgilaydi.
Mavjud bazani ko'chirsangiz, undagi egalik va adminlar saqlanadi; eski BOT_OWNER_ID o'tkazilgan adminlikni qaytarmaydi.
Mahalliy baza shaxsiy ma'lumotlarni o'z ichiga olgani uchun umumiy tarqatiladigan ZIPga qo'shilmagan.

## 6. Doimiy xizmat

```bash
sudo install -m 644 korrupsiya-bot.service /etc/systemd/system/korrupsiya-bot.service
sudo systemctl daemon-reload
sudo systemctl enable --now korrupsiya-bot
sudo systemctl status korrupsiya-bot --no-pager
sudo journalctl -u korrupsiya-bot -n 50 --no-pager
```

`/usr/bin/java` Java 21+ ga tegishli bo'lsin. Boshqa manzilda bo'lsa xizmatdagi ExecStart yo'lini moslang.
Logda `Telegram bot ishga tushdi: @korrupsiya_1_bot` ko'rinishi kerak.
Botda `/start` bosib tekshiring. Foydalanuvchi tasdig'i:
`Murojaatingiz qabul qilindi. Tez orada siz bilan aloqaga chiqiladi.`
Adminlar telefon orqali bog'lanadi; bot ichida javob yuborish funksiyasi mavjud emas.

Qo'lda vaqtincha ishga tushirish: xizmat to'xtatilgan holda `/opt/korrupsiya-bot/run.sh`.

## Yangilash

```bash
sudo systemctl stop korrupsiya-bot
# Shu paytda data/ papkasining zaxira nusxasini oling.
sudo install -m 644 YANGI_JAR_FAYL /opt/korrupsiya-bot/korrupsiya-bot.jar
sudo systemctl start korrupsiya-bot
sudo journalctl -u korrupsiya-bot -n 30 --no-pager
```

Yangilashda server.env va data/ saqlanadi. JAR faylini almashtirish yetarli.
Paket lokal Java 21 muhitida testlanadi; systemd xizmatini serverning o'zida tekshirish kerak.
