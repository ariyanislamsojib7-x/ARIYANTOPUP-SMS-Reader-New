# ARIYANTOPUP SMS Reader — GitHub APK Build

## GitHub-এ আপলোড
1. ZIP Extract করুন।
2. Extract করা ফোল্ডারের ভেতরের সব ফাইল/ফোল্ডার (বিশেষ করে `.github` সহ) আপনার `Sms-Reader` repository-র root-এ আপলোড করুন।
3. আগে থেকে একই ফাইল থাকলে replace/overwrite করুন। `.github` ফোল্ডারটি বাদ দেবেন না।
4. GitHub → Actions → `Build ARIYANTOPUP SMS Reader APK` → `Run workflow` চাপুন।
5. সফল হলে Build run-এর নিচের Artifacts থেকে `ARIYANTOPUP-SMS-Reader-debug-apk` ডাউনলোড করুন। ZIP Extract করে `app-debug.apk` পাবেন।

## গুরুত্বপূর্ণ
- এই প্যাকেজটি Android APK build করার source এবং GitHub Actions workflow সাজিয়ে দেয়।
- Website backend deploy করার ফাইল এতে নেই।
- Build successful হওয়া মানেই SMS matching বা automatic payment approval সঠিকভাবে কাজ করছে—এমন নিশ্চয়তা নয়; আলাদাভাবে পরীক্ষা করতে হবে।
- অ্যাপের বর্তমান UI/source অপরিবর্তিত রাখা হয়েছে; workflow-টি repository root-এ রাখা হয়েছে যাতে GitHub Actions ঠিকভাবে Android project build করতে পারে।
