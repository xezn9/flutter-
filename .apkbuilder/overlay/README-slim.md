# Glasmio المصغّرة (الشريط السفلي + الزر)
- انسخ هذا المجلد مكان مجلد library القديم، وانقل مجلد app مالتك إليه.
- احذف من app/build.gradle.kts سطرَي glasmio-scaffold و glasmio-preference، وأضف implementation(project(":glasmio-ui")).
- تُحزم فقط الأيقونات المكتوبة كنص في app/src/main. للأسماء المركّبة وقت التشغيل أضف في gradle.properties:
  glasmio.sfcompose.keep=name1,name2
