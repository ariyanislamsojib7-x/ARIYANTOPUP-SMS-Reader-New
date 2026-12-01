# ARIYANTOPUP SMS Reader — Android + Website Sync

## এই আপডেটে যা আছে
- bKash/Nagad সম্পর্কিত incoming SMS থেকে শুধু Method, Amount, TrxID, Sender ও সময় লোকালি শনাক্ত করা হয়। সম্পূর্ণ SMS body সার্ভারে পাঠানো হয় না এবং নতুন History-তেও রাখা হয় না।
- অ্যাপ চালু করে SMS monitoring ON করলে একটি ongoing foreground notification দেখায়: `ARIYANTOPUP SMS Reader is running`। Recent Apps থেকে অ্যাপ সরালেও Service চালু থাকার জন্য কনফিগার করা হয়েছে।
- Android WorkManager ব্যবহার করে SMS আসার সময়সহ Sync কাজ স্থায়ী Queue-তে থাকে। ইন্টারনেট না থাকলে পাঠানোর চেষ্টা করে না; নেটওয়ার্ক ফিরলে স্বয়ংক্রিয়ভাবে সার্ভারে পাঠায়। সার্ভার SMS-এর আসল receivedAt এবং Pending payment-এর createdAt-এর পার্থক্য সর্বোচ্চ ৫ মিনিট হলে Method + TrxID + Amount মিলিয়ে Auto Approve করে। Upload দেরিতে হলেও ৫ মিনিট হিসাব হবে SMS আসার সময় থেকে, সার্ভারে পৌঁছানোর সময় থেকে নয়।
- ফোন Restart হলে আগে Monitoring ON করা থাকলে Boot Receiver Service আবার চালুর চেষ্টা করে। কিছু Android/XOS সংস্করণে Auto-start restriction থাকতে পারে; তখন অ্যাপ একবার খুলে চালু করতে হবে।
- bKash SMS-এ `Ref` না থাকলেও বা `Ref 2.` / `Ref 11.` থাকলেও Method + Amount + TrxID শনাক্ত করে; Android multipart SMS হলে অংশগুলো একত্র করে সম্পূর্ণ মেসেজ parse করে। Nagad-এর incoming-money format-ও শনাক্ত করে; Send Money/Cash Out/Refund/Failed ধরনের বার্তা বাদ দেয়।
- Backend Sender ID-ও গ্রহণ করে এবং Render-এর `SMS_READER_ALLOWED_SENDERS`-এ exact match না হলে কোনো Auto Approval করে না।
- SMS আগে এলে এবং Customer পরে Pending Payment জমা দিলেও Backend বিদ্যমান SMS Event-এর সঙ্গে পরে Match করে, তবে SMS ও Pending Payment-এর আসল সময়ের পার্থক্য ৫ মিনিটের মধ্যে হতে হবে।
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
8. Recent Apps থেকে অ্যাপ সরিয়ে, স্ক্রিন বন্ধ রেখে নিজের অনুমোদিত test payment notification দিয়ে পরীক্ষা করুন। Admin Panel → Orders & Payments → SMS Reader-এ Event দেখুন।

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
