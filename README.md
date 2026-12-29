# SZ_ANTIKORUPSIYA — Telegram bot

Java 21, Spring Boot 4.1.1, Maven va faylli H2 bazasi. Alohida MySQL/PostgreSQL o'rnatish shart emas.
Bot uzoq polling orqali ishlaydi; localhost sahifasi yoki ochiq port kerak emas.

## Ishga tushirish

PowerShell / IntelliJ terminali:

```powershell
cd D:\JavaProject\korrupsiya-bot
.\Initialize-Bot.ps1
.\Build-Bot.ps1
.\Start-Bot.ps1
```

Token `bot.local.properties` lokal faylida saqlanadi; kodga va Gitga kiritilmaydi.
Token avval saqlangan bo'lsa, Initialize qadamini o'tkazib yuboring.
PowerShell skriptni bloklasa, joriy terminal uchun `Set-ExecutionPolicy -Scope Process Bypass` ishlatish mumkin.
JDK va Maven o'rnatilgan IntelliJ hamda lokal keshlardan avtomatik qidiriladi.
Maven kutubxonalari `D:\.m2-korrupsiya` da saqlanadi.
Oddiy ochish uchun `START-BOT.cmd` ni ikki marta bosing.
Hozirgi fon jarayonini to'xtatish: `.\Stop-Bot.ps1`. IntelliJdan Run bosishdan oldin fon botni to'xtating.

## Birinchi asosiy admin — Xojiakbar

1. Botda `/start`, so'ng `/myid` yuboring.
2. Chiqqan raqamli Telegram ID ni `bot.local.properties` ichidagi `bot.owner-id=0` o'rniga yozing.
3. Botni Ctrl+C bilan to'xtatib, `.\Start-Bot.ps1` orqali qayta yoqing.
4. `/admin` yuboring. Siz birinchi asosiy adminsiz.

ID belgilanmaguncha bot /start va /myid ga javob beradi, murojaatlarni yig'maydi.
Begona foydalanuvchi birinchi bo'lib Start bosishi uni admin qilmaydi.
Keyingi ishga tushirishlarda asosiy admin **bazadan** olinadi: eski `bot.owner-id` sozlamasi adminlikni qaytarmaydi.

## Adminlar: siz va yana 2 kishi

Yangi admin oldin botda `/start` va `/myid` yuboradi. So'ng asosiy admin:

```text
/addadmin 123456789
/addadmin 987654321
/admins
```

Jami ko'pi bilan 3 ta admin. Qo'shimcha admin boshqasini tayinlay olmaydi.
`/admins` ro'yxati va adminlarni boshqarish menyusi **faqat asosiy adminga** ko'rinadi.
Qo'shimcha adminlar faqat o'ziga avtomatik kelgan arizalarni ko'radi va arizadagi telefon orqali fuqaro bilan bog'lanadi.
Ularning menyusida faqat `/start` qisqa ma'lumoti bor. `/admin`, `/requests`, `/view`, `/admins` va boshqaruv buyruqlari qo'lda yozilsa ham ularga ochilmaydi.
Bot ichida javob yuborish funksiyasi hech bir rol uchun mavjud emas.
Adminlikdan chiqarish ham faqat asosiy admin orqali bajariladi.
Telegramning buyruqlar menyusi har bir adminning shaxsiy chatiga alohida qo'yiladi.
Adminlik o'zgarganda menyu avtomatik yangilanadi; qo'lda /admins yozish ham serverda faqat asosiy adminga ruxsat etiladi.
Adminni olib tashlash: `/removeadmin ID`.

Asosiy adminlikni boshqa **amaldagi** adminga topshirib, o'zingiz adminlikdan chiqish:

```text
/transferowner 123456789 TASDIQLAYMAN
```

`TASDIQLAYMAN` bo'lmasa, bot oqibatini tushuntiradi va hech narsani o'zgartirmaydi.
Tasdiqlangandan keyin eski egasi oddiy foydalanuvchiga aylanadi, yangi egasi adminlarni boshqaradi.
Botni qayta yoqish bu o'zgarishni bekor qilmaydi. Adminlikdan chiqarilgan kishiga navbatdagi maxfiy xabarlar yuborilmaydi.

## Foydalanuvchi oqimi

`/start` rasmdagi salomlashuv, tushuntirish va quyidagi shablonni beradi. Hudud va Holat majburiy:

```text
📍 Hudud: Jizzax sanoat zonasi, korxona manzili
📝 Holat: Sodir bo'lgan voqeani qisqacha yozing.
```

Foydalanuvchi barchasini **bitta xabarda** yuboradi.
Ism, familiya, yashash joyi va telefon ixtiyoriy. Telefon berilsa, 9 raqam yoki +998 formatida yoziladi.
Holat 10–2500 belgidan iborat; bir necha qator bo'lishi mumkin.
Noto'g'ri yoki chala shablon saqlanmaydi, tushunarli xabar va shablon qaytariladi.

Foto/video **ixtiyoriy**. Shablonni foto/video izohiga yozish mumkin (Telegram izoh uzunligini cheklaydi).
Yoki avval matn, so'ng 10 daqiqa ichida foto/video yuboriladi — shu foydalanuvchining oxirgi murojaatiga biriktiriladi.
Albomingizda matn birinchi rasm/video izohida bo'lsin. Rasmlar/videolar bir xil album ID orqali bog'lanadi.
Hujjat ko'rinishidagi fayllar hozir qo'llab-quvvatlanmaydi: Telegramning foto/video yuborishidan foydalaning.

Murojaat bazaga saqlanadi, **barcha amaldagi adminlar** matn va ilovalarni oladi.
Yangi yuborilgan bot xabarlari va foto/videolarni nusxalash, saqlash va boshqa chatga yuborish mumkin.
Avval himoyalangan holda yuborilgan xabarlarning cheklovi bu yangilanish bilan o'zgarmaydi.
Foydalanuvchi `Murojaatingiz qabul qilindi! Tez orada siz bilan aloqaga chiqiladi.` xabarini oladi.
Bot faqat shaxsiy chatda ishlaydi; guruhga shaxsiy ma'lumot chiqarmaydi.
Bot Telegram ID'ni saqlaydi; murojaatni amaldagi adminlar ko'radi. Shaxsiy maydonlar talab qilinmaydi.

## Arizani ko'rish va bog'lanish

```text
/requests
/view 1
```

Yuqoridagi ko'rish buyruqlari faqat asosiy admin uchun. Qo'shimcha adminlar arizani avtomatik oladi.
Har bir arizada telefon ko'rsatiladi; admin fuqaro bilan botdan tashqarida bog'lanadi.
Telegram username bo'lishi majburiy emas.

## Server paketi

Docker bilan o'rnatish: [deploy/DOCKER-README.md](deploy/DOCKER-README.md).
`.\Package-Docker.ps1` manba fayllari bilan `dist/korrupsiya-bot-docker.zip` yaratadi.
Paket ichida tokenni `server.env` ga yozib, `docker compose up -d --build` buyrug'i bilan yoqing.
Docker bazani alohida `korrupsiya-bot-data` volume ichida saqlaydi.
Loyiha papkasida ishlatsangiz, avval `Copy-Item .\deploy\server.env.example .\server.env`
bilan sozlama nusxasini yarating va tokenni kiriting. Docker JAR'ni koddan o'zi yig'adi;
`target/` papkasini serverga yuklash shart emas.

`dist/` papkasida ishga tushadigan JAR va server ZIP paketi tayyorlanadi.
Linux xizmat fayli va o'rnatish tartibi: [deploy/SERVER-README.md](deploy/SERVER-README.md).
Testlab paketlash: `Package-Server.ps1`. Oldin yig'ilgan JAR uchun: `Package-Server.ps1 -SkipBuild`.

## Saqlash va yetkazish

- `data/korrupsiya.mv.db`: foydalanuvchilar, adminlar, murojaatlar, media file ID va xabar navbati.
- `data/` papkasini o'chirmang. Zaxira olishda botni to'xtatib, papkani nusxalang.
- Internet uzilganda navbat bazada qoladi; qayta urinish avtomatik davom etadi.
- Bir update qayta kelsa, murojaat qayta yozilmaydi.
- Telegram xabarni qabul qilgan ondagi favqulodda uzilishda javobni qayta jo'natish ehtimoli bor (Telegram sendMessage idempotency kalitiga ega emas).
- Botni bir vaqtning o'zida faqat bitta jarayonda ishga tushiring.
- Kompyuter o'chiq bo'lsa bot javob bermaydi; doimiy xizmat uchun keyin serverga joylashtiriladi.

## Tekshirish

```powershell
.\Build-Bot.ps1 -Offline
```

Testlar shablon validatsiyasi, ruxsatlar, 3 admin chegarasi, egalikni topshirish, restartda eski egani qaytarmaslik,
3 adminga yetkazish navbati, foto/video album, rollback, qayta update va Telegram HTTP so'rovlarini tekshiradi.
Testlar haqiqiy Telegramga xabar yubormaydi.

## IntelliJ IDEA

Shu papkadagi `pom.xml` ni Maven project sifatida oching. Project SDK: **21**.
Working directory loyihaning ildizi bo'lsin: `D:\JavaProject\korrupsiya-bot`.
`BotApplication.main()` orqali yoki terminaldan `Start-Bot.ps1` bilan ishga tushiring.
`SZ_ANTIKORUPSIYA` — salomlashuvdagi sarlavha. Hozirgi username: `@korrupsiya_1_bot`.
Username almashtirish BotFather orqali bajariladi; almashtirilsa `bot.username` ni ham moslang.

Manbalar: [Telegram Bot API](https://core.telegram.org/bots/api), [Spring Boot](https://docs.spring.io/spring-boot/4.1/).
