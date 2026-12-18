NIGRAN v3.0
1) Firebase: Authentication > Sign-in method > Anonymous کو Enable کریں۔
2) Firestore > Rules میں firestore.rules کا متن پیسٹ کر کے Publish کریں۔
3) Firestore > Data میں مجموعہ licenses بنائیں، دستاویز کی آئی ڈی = لائسنس کی (مثلاً NGR-TEST-0001)، خانے:
   key (string) = وہی کی
   schoolName (string) = ادارے کا نام
   schoolId (string) = خالی
   status (string) = active   (بلاک کرنے کے لیے blocked)
   type (string) = timed   (پرمننٹ کے لیے permanent)
   expiresAt (timestamp) = ختم ہونے کی تاریخ (permanent میں ضروری نہیں)
   deviceId (string) = خالی   (ڈیوائس ری سیٹ کے لیے دوبارہ خالی کر دیں)
   activatedAt (number) = 0
   maxTeacherDevices (number) = 5
   offlineGraceDays (number) = 7
   note (string) = کوئی نوٹ
