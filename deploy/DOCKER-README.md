# Docker orqali serverga o'rnatish

Serverda Docker Engine va Docker Compose bo'lsin. Bot Linux konteynerida Java 21 bilan ishlaydi.
Docker koddan JAR'ni o'zi yig'adi: serverga Maven yoki JDK o'rnatish, `target/` yuklash kerak emas.
Yig'ish vaqtida Maven va kutubxonalar yuklanadi; birinchi yig'ish ko'proq vaqt oladi.
Konteyner nomi: `korrupsiya-bot`. Obraz nomi: `korrupsiya-bot:1.0.0`.

## Yangi botga ulash

Bot: `@anti_korrupsiya_sz_bot`. Token faqat shaxsiy `server.env` fayliga yoziladi.
Yangi bot `anti_korrupsiya_sz.mv.db` bazasidan foydalanadi; oldingi `korrupsiya.mv.db`
fayli shu volume ichida saqlanib qoladi. Eski botning update raqamlari, media ID'lari va
xabar navbati yangi botga ko'chirilmaydi. Yangi botda adminlar avval `/start` bosishi kerak.
Boshlang'ich asosiy admin ID: `6804133156`. Boshqa odamni qo'shib, egalikni topshirish:
`/addadmin ID`, keyin `/transferowner ID TASDIQLAYMAN`. Topshiruvchi adminlikdan chiqadi.
Bu Telegram BotFather'dagi bot egasini o'zgartirmaydi.

## Ishga tushirish

`korrupsiya-bot-docker.zip` arxivini alohida papkaga oching va shu papkaga kiring.
Git orqali yuklagan bo'lsangiz, `compose.yaml` turgan loyiha papkasiga kiring.

```sh
[ -f server.env ] || cp deploy/server.env.example server.env
nano server.env
```

`BOT_TOKEN` qiymatiga BotFather tokenini yozing. `BOT_OWNER_ID=6804133156` asosiy adminingiz.
`server.env` faylini boshqalarga yubormang va Git'ga qo'shmang.

```sh
chmod 600 server.env
docker compose up -d --build
docker compose logs -f --tail=50 bot
```

`Ctrl+C` faqat log oynasini yopadi; bot ishlashda davom etadi.
Botga `/start` yuborib tekshiring. Bot uchun ochiq port yoki domen kerak emas;
serverdan Telegramga HTTPS orqali chiqish bo'lishi kerak.

**Serverdagi botni yoqishdan oldin shu token bilan kompyuterda ishlayotgan botni to'xtating.**
Bir token bilan faqat bitta bot nusxasi ishlasin. Eski systemd xizmatini ham parallel yoqmang.

## Baza va qayta ishga tushirish

Arizalar, adminlar va navbat `korrupsiya-bot-data` nomli Docker volume ichida saqlanadi.
Yangi, bo'sh volume bilan boshlasangiz, mahalliy kompyuterdagi ma'lumotlar avtomatik o'tmaydi.

```sh
docker compose restart bot
docker compose stop bot
docker compose up -d
```

`docker compose down` ham bazani saqlaydi. **`docker compose down -v` va
`docker volume rm korrupsiya-bot-data` bazani o'chiradi — ularni ishlatmang.**

## Hozirgi bazani ko'chirish (ixtiyoriy)

Mahalliy botni ham, serverdagi botni ham to'xtating. Mahalliy `data/anti_korrupsiya_sz.mv.db`
faylini serverdagi paket papkasiga nusxalang. Mavjud server bazasi bo'lsa, avval zaxira oling:

```sh
docker compose stop bot
docker compose cp bot:/app/data/anti_korrupsiya_sz.mv.db ./korrupsiya-backup.mv.db
```

Quyidagilar serverdagi bazani nusxalangan mahalliy baza bilan almashtiradi:

```sh
docker compose create bot
docker compose cp ./anti_korrupsiya_sz.mv.db bot:/app/data/anti_korrupsiya_sz.mv.db
docker compose run --rm --no-deps --user 0:0 --cap-add CHOWN --cap-add FOWNER --entrypoint sh bot -c 'chown 10001:10001 /app/data/anti_korrupsiya_sz.mv.db && chmod 600 /app/data/anti_korrupsiya_sz.mv.db'
docker compose up -d
```

Baza uchun parol o'rnatilgan bo'lsa, `server.env` ichidagi `BOT_DB_PASSWORD` ham o'sha bo'lsin.
Bir nechta konteynerni bir xil H2 bazasi bilan ishga tushirmang.

## Yangi versiya

Git orqali o'rnatilgan botni yangilash uchun `compose.yaml` turgan papkada:

```sh
git pull --ff-only
docker compose up -d --build
```

ZIP orqali o'rnatilgan bo'lsa, yangilangan manba fayllari va Dockerfile'ni almashtirib,
`docker compose up -d --build` bajaring. O'zingizning `server.env` faylingiz va volume saqlansin.
Yangilashdan oldin baza zaxirasini oling.

`target/...jar: not found` xatosi chiqsa, eski Dockerfile ishlayapti: `git pull --ff-only` bajaring.
`docker logs` da `No such container` chiqishi konteyner hali yig'ilmagan yoki yaratilmaganini bildiradi.

`exec /sbin/docker-init: operation not permitted` xatosi hostdagi Docker init yordamchisiga
tegishli. Bu loyiha `init: false` bilan Java'ni bevosita ishga tushiradi. Eski konteynerni
yangilangan sozlama bilan qayta yarating (baza volume ichida saqlanadi):

```sh
git pull --ff-only
docker compose up -d --no-build --force-recreate bot
docker compose logs -f --tail=50 bot
```

### Snap Docker'da Java uchun `operation not permitted`

Java ham ishga tushmayotgan bo'lsa, hostdagi Snap/AppArmor bilan `no-new-privileges`
mos kelmayotgan bo'lishi mumkin. Avval token va bazasiz tekshiring:

```sh
snap list docker
docker run --rm --network none --cap-drop ALL --security-opt no-new-privileges:false --entrypoint java korrupsiya-bot:1.0.0 -version
```

Java versiyasi chiqsa, faqat shu loyiha uchun moslik sozlamasini `.env` ga yozing:

```sh
printf '%s\n' 'BOT_NO_NEW_PRIVILEGES=false' >> .env
docker compose up -d --no-build --force-recreate bot
docker compose logs --tail=50 bot
```

Bu bitta qo'shimcha himoya parametrini o'chiradi. Botning alohida foydalanuvchisi,
capability cheklovlari va faqat o'qiladigan fayl tizimi saqlanadi. Odatiy qiymat `true`.
Serverdagi AppArmor'ni butunlay o'chirish yoki konteynerga `privileged` berish kerak emas.
`false` bilan ham Java ochilmasa, bu parametrni o'zgartirish yetarli emas:
`journalctl -k --since '-5 min' --no-pager` orqali hostdagi rad etish sababini tekshiring.

## Loyihadan paket tayyorlash (Windows)

```powershell
.\Package-Docker.ps1
```

Bu buyruq mahalliy testlarni bajaradi va Docker uchun manba fayllari bilan
`dist/korrupsiya-bot-docker.zip` yaratadi. Docker serverda JAR'ni shu manbalardan yig'adi.
Mahalliy build/test oldin bajarilgan bo'lsa: `.\Package-Docker.ps1 -SkipBuild`.
Arxivga haqiqiy token, mahalliy baza va loglar qo'shilmaydi.
