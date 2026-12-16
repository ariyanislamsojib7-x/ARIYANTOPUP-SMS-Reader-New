# ARIYANTOPUP SMS Reader — Android + Website Sync

## Backend Connection Settings আপডেট
- Website HTTPS URL, Private Device Token এবং ঐচ্ছিক Firebase API Key এখন অ্যাপের Backend Connection Settings থেকে সংরক্ষণ করা যায়।
- Firebase API Key ফাঁকা রাখা যাবে; এতে বর্তমান Render/Website Sync-এর কাজ অপরিবর্তিত থাকবে।
- এই সংস্করণে Firebase API Key শুধু ফোনে সংরক্ষণ করা হয়; Firebase SDK/Database সংযোগ চালু করা হয়নি। Firebase ব্যবহার করতে হলে নির্দিষ্ট Firebase Project ও প্রয়োজনীয় সার্ভিস আলাদাভাবে যুক্ত করতে হবে।

## এই আপডেটে যা আছে
- bKash/Nagad সম্পর্কিত incoming SMS থেকে শুধু Method, Amount, TrxID ও SMS সময় লোকালি শনাক্ত করা হয়। সম্পূর্ণ SMS body সার্ভারে পাঠানো হয় না এবং নতুন History-তেও রাখা হয় না।
- অ্যাপ চালু করে SMS monitoring ON করলে একটি ongoing foreground notification দেখায়: `ARIYANTOPUP SMS Reader is running`। Recent Apps থেকে অ্যাপ সরালেও Service চালু থাকার জন্য কনফিগার করা হয়েছে।
- Android WorkManager ব্যবহার করে SMS আসার সময়সহ Sync কাজ স্থায়ী Queue-তে থাকে। ইন্টারনেট না থাকলে পাঠানোর চেষ্টা করে না; নেটওয়ার্ক ফিরলে স্বয়ংক্রিয়ভাবে সার্ভারে পাঠায়। Backend শুধু SMS-এর parsed metadata গ্রহণ করে এবং Admin Panel-এ দেখায়। SMS Event নিজে থেকে Deposit, Order বা Wallet approve করে না। Admin-কে নিজের bKash/Nagad account-এ আসল লেনদেন যাচাই করে সঠিক Pending request হাতে Approve করতে হবে।
- ফোন Restart হলে আগে Monitoring ON করা থাকলে Boot Receiver Service আবার চালুর চেষ্টা করে। কিছু Android/XOS সংস্করণে Auto-start restriction থাকতে পারে; তখন অ্যাপ একবার খুলে চালু করতে হবে।
- bKash SMS-এ `Ref` না থাকলেও বা `Ref 2.` / `Ref 11.` থাকলেও Method + Amount + TrxID শনাক্ত করে; Android multipart SMS হলে অংশগুলো একত্র করে সম্পূর্ণ মেসেজ parse করে। Nagad-এর incoming-money format-ও শনাক্ত করে; Send Money/Cash Out/Refund/Failed ধরনের বার্তা বাদ দেয়।
- বর্তমান API-তে শুধু method, amount, trxId এবং timestamp পাঠানো হয়; Sender ID বা সম্পূর্ণ SMS body পাঠানো হয় না।
- Backend-এর Matching Result সহায়ক তথ্য; এটি পেমেন্টের চূড়ান্ত প্রমাণ নয় এবং নিজে থেকে কোনো অর্থ বা অর্ডার অনুমোদন করে না।
- Duplicate TrxID দ্বিতীয়বার নতুন Event বা Payment হিসেবে প্রসেস হয় না।
- `SMS_READER_ALLOWED_SENDERS`-এ প্রকৃত bKash/Nagad sender ID/shortcode comma দিয়ে আলাদা করে দিতে হবে। ভুল বা অনুমান করা sender ID দেবেন না।

## অত্যন্ত গুরুত্বপূর্ণ পেমেন্ট নিরাপত্তা
SMS Match মানে শুধু তথ্যগুলো একটি Pending Payment-এর সঙ্গে মিলে গেছে। SMS sender বা message spoof করা সম্ভব; তাই SMS একা টাকা পাওয়ার নির্ভরযোগ্য/চূড়ান্ত প্রমাণ নয়। কোনো SMS Event নিজে থেকে Wallet Credit বা Order Approval করে না। Admin-কে নিজের bKash/Nagad account-এর আসল লেনদেন যাচাই করে Website-এর সংশ্লিষ্ট Pending Deposit অথবা Order Payment থেকে Approve করতে হবে।

- Add Money Approve করলে শুধু Wallet balance বাড়বে।
- Diamond Order Payment Approve করলে শুধু সংশ্লিষ্ট Order তৈরি হবে; Wallet-এ টাকা যোগ হবে না।
- একই TrxID একাধিকবার Credit/Approve করা যাবে না।
- Supplier API/diamond delivery আলাদা Integration; এই SMS Reader শুধু payment matching করে।

## Android Studio থেকে APK Build
এই ZIP-এ Source Project আছে, Signed APK নয়। Android Studio-তে `ARIYANTOPUP-SMS-Reader` ফোল্ডার Open করে Gradle Sync করুন, তারপর Build > Build APK(s) দিন। `gradle`/Android SDK ছাড়া এই source ZIP থেকে এখানে APK Build করা হয়নি।

## ফোনে সেটআপ
1. APK Install করে অ্যাপ খুলুন।
2. SMS Permission Allow করুন। Notification Permission Allow করুন, যাতে Running notification দেখা যায়।
3. `SMS Permission দিন ও চালু করুন` চাপুন। Running notification দেখা উচিত।
4. Website HTTPS URL দিন: `https://ariyan-9.onrender.com`।
5. বর্তমান ওয়েবসাইটের URL `https://ariyan-9.onrender.com` দিন। Render Environment-এ `SMS_READER_DEVICE_TOKEN` নামে শক্তিশালী Secret সেট করুন। একই Secret অ্যাপে দিন; Secret কাউকে বা Public GitHub-এ দেবেন না।
6. Sync checkbox চালু করে `Save Sync Settings` চাপুন।
7. Infinix/XOS Settings-এ App Management/Auto-start বা Special App Access-এ ARIYANTOPUP SMS Reader-এর Auto-start অনুমতি দিন। Battery settings-এ Unrestricted/Don't optimize বা Allow background activity থাকলে সেটি দিন। Menu-র নাম XOS version অনুযায়ী বদলাতে পারে।
9. Recent Apps থেকে অ্যাপ সরিয়ে, স্ক্রিন বন্ধ রেখে নিজের অনুমোদিত test payment notification দিয়ে পরীক্ষা করুন। Admin Panel → Orders & Payments → SMS Reader-এ Event দেখুন।

## সীমাবদ্ধতা
- Android Settings থেকে Force Stop করলে Android অ্যাপের SMS receiver ও Service বন্ধ রাখে; অ্যাপ আবার খুলতে হবে।
- Battery saver, OEM task killer, permission revoke, ফোন বন্ধ, SIM/network সমস্যা বা SMS permission না থাকলে capture বন্ধ/বিলম্বিত হতে পারে। 24/7 availability শতভাগ নিশ্চয়তা দেওয়া যায় না।
- WorkManager internet না থাকলে কাজ Queue করে; Sync setting বন্ধ করলে queued sync task পাঠানো হবে না।
- SMS parser ভুল Amount/TrxID ধরতে পারে; Admin Panel-এ actual account transaction যাচাই বাধ্যতামূলক।
- Personal bKash/Nagad SMS integration কোনো official payment gateway/API নয়। পূর্ণ স্বয়ংক্রিয় payment confirmation চাইলে অনুমোদিত official merchant API বা payment provider প্রয়োজন।

## Backend Deploy
1. Website source ZIP থেকে `ariyan-main` project deploy করুন।
2. Render Environment-এ `SMS_READER_DEVICE_TOKEN` সেট করুন এবং বিদ্যমান `FFX-PASS`, Supabase ও অন্যান্য প্রয়োজনীয় Environment Variable অক্ষত রাখুন।
3. Deploy শেষে Admin Panel → Orders & Payments → SMS Reader-এ event এবং Matching Result দেখুন।
4. `Pending payment matched` দেখালেও নিজের bKash/Nagad account-এ টাকা নিশ্চিত না করে Approve করবেন না। সংশ্লিষ্ট Deposit বা Order Payment table থেকে Admin Approve করুন।

## KeyAuth Username + Password Login

- অ্যাপ চালু হলে প্রথমে KeyAuth login screen দেখাবে; সফল login ছাড়া SMS Reader dashboard খোলা হবে না।
- KeyAuth Application Name, Owner ID এবং App Version সরাসরি source code-এ fixed: `Ariyanislamsojib7's Application`, `aBrFIHuaax`, `1.0`। অ্যাপের Login screen থেকে এগুলো পরিবর্তন করার কোনো সেটিংস নেই।
- KeyAuth Dashboard-এ আপনার Application-এর Users অংশে username/password তৈরি করুন। এরপর অ্যাপে সেই username/password দিয়ে login করুন।
- Password এই ফোনে সংরক্ষণ করা হয় না। Login সফল হলে বর্তমান সেশনে Dashboard খুলবে; অ্যাপ নতুন করে চালু করলে আবার login করতে হবে।
- Logout করলে SMS monitoring বন্ধ হয়। পরেরবার login করে চাইলে আবার চালু করতে পারবেন।
- Authentication KeyAuth API 1.3-এর official init এবং username/password login flow ব্যবহার করে। API documentation: https://docs.keyauth.cc/api/getting-started/initialization এবং https://docs.keyauth.cc/api/getting-started/login
- KeyAuth App Name/Owner ID/Version source code-এ স্থির রাখা হয়েছে। এগুলো APK-এর ভিতর থেকে শতভাগ গোপন রাখা যায় না; APK বিশ্লেষণ করলে string দেখা সম্ভব। KeyAuth application-এ username/password তৈরি না থাকলে login হবে না।


## এই সংস্করণের অতিরিক্ত পরীক্ষা
- `Test Server Connection` HTTPS URL-এর `/api/device/payment-sms` route-এ Bearer Token-সহ OPTIONS request পাঠায়। এটি কোনো টাকা, পেমেন্ট, Wallet Credit বা SMS event তৈরি করে না।
- HTTP 2xx হলে API route সাড়া দিয়েছে। HTTP 401/403 হলে Token প্রত্যাখ্যাত। HTTP 404 হলে route পাওয়া যায়নি। HTTP 405 হলে সার্ভার/API পাওয়া গেলেও OPTIONS পরীক্ষা সমর্থিত নয়; এ অবস্থায় Token যাচাই নিশ্চিত বলা যাবে না।
- `ডেমো SMS দেখান` শুধু ফোনের লোকাল History-তে DEMO row যোগ করে। এটি আসল SMS parser বা Server ingestion পরীক্ষা করে না এবং সার্ভারে পাঠায় না।
- আসল SMS না পাঠিয়ে সার্ভারে end-to-end test event যাচাই করতে Backend-এ আলাদা authenticated, test-only endpoint (যেমন `/api/device/test-sms`) যোগ করতে হবে, যা স্পষ্টভাবে `testMode` event হিসেবে গ্রহণ করবে এবং কখনো Payment/Wallet/Order তৈরি করবে না। এই ZIP-এ Backend source নেই, তাই server-side endpoint এখানে তৈরি বা যাচাই করা সম্ভব হয়নি।
- BootReceiver manifest-এ নিবন্ধিত হয়েছে এবং reboot-এর পরে Monitoring চালু থাকলে Service পুনরায় চালুর চেষ্টা করবে। Android/OEM-এর ব্যাটারি ও auto-start সীমাবদ্ধতা থাকতে পারে।
- Logout এখন শুধু Dashboard session বন্ধ করে; Monitoring চালু থাকলে service চলতে থাকবে। Pause করলে বন্ধ হবে। Android Settings-এর Force Stop অ্যাপ/receiver/service বন্ধ করে দেয়।


## স্ক্রিনশট অনুযায়ী UI ও প্রথমবারের Permission আপডেট
- Home, লেনদেন এবং Settings স্ক্রিনকে দেওয়া চারটি রেফারেন্স স্ক্রিনশটের বিন্যাস/রঙের কাছাকাছি করে সাজানো হয়েছে। নিচের Navigation স্থির থাকে; শুধু মাঝের কনটেন্ট স্ক্রল হয়।
- লেনদেন স্ক্রিনে TrxID/পরিমাণ/মেথড সার্চ, সব/ব্যবহৃত/অব্যবহৃত ফিল্টার এবং bKash/Nagad-ভিত্তিক কার্ড আছে।
- প্রথমবার অ্যাপ খুললে Login-এর আগেই Android-এর SMS permission prompt দেখানো হয়; এরপর Android 13+ এ Notification permission prompt দেখানো হয়।
- Permission prompt Android নিজেই দেখায়। ব্যবহারকারীকে Allow চাপতে হবে; অ্যাপ নিজে থেকে অনুমতি দিতে পারে না। Autostart এবং কিছু নির্মাতার Battery/Background restriction Android Settings-এ ব্যবহারকারীকে চালু করতে হয়।
- Permission prompt আগে প্রত্যাখ্যান করা থাকলে Android নীতি অনুযায়ী পরেরবার prompt নাও দেখাতে পারে; তখন Settings থেকে অনুমতি চালু করতে হবে।


## Navigation icon ও Status bar position update
- নিচের Home, Transactions, Settings navigation-এ বাস্তব Material Home, Receipt/Transactions এবং Settings icon বসানো হয়েছে; প্রতিটি আইকন বাংলা লেখার উপরে থাকে।
- Dashboard-এর উপরের অংশ Android status bar inset মেনে নিচে নামানো হয়েছে, যাতে শুভ দুপুর, Online এবং Logout ফোনের সময়/স্ট্যাটাস আইকনের সঙ্গে ধাক্কা না খায়।


## Navigation ও Settings সুইচ আপডেট
- নিচের Home, Transactions ও Settings নেভিগেশনে বাস্তব Material আইকন রাখা হয়েছে; আইকন লেবেলের উপরে দেখায়।
- Dashboard-এর শিরোনাম/লগআউট অংশ Status Bar inset মেনে নিচে নামে, ফলে ফোনের সময় ও স্ট্যাটাস আইকনের সঙ্গে ওভারল্যাপ হওয়ার কথা নয়।
- Settings-এর “সব সময় চালু রাখুন” এখন Switch। ON করলে SMS monitoring/Foreground Service চালু করার চেষ্টা করে; OFF করলে monitoring বন্ধ করে।
