# R8 規則。呢個 app 完全冇反射、冇 JNI、冇序列化，所以正常嘅 shrink 唔會拆爛嘢，
# 下面只留必要嘅幾條。

# 兩隻內置字型同碼表而家喺 assets（見 :shared 嘅 platform），資源縮減唔掂 assets，
# 所以唔使再 keep R$font。

# Compose 嘅 stability 推斷會讀返 @Stable／@Immutable，唔好剝走佢哋。
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault

# Kotlin 嘅行號資料。R8 會 obfuscate，出事嗰陣要對得返 stack trace。
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# 崩潰訊息會直接顯示喺載入頁（AppViewModel.error），唔好剝走 exception 名。
-keepattributes Signature,Exceptions,InnerClasses,EnclosingMethod

# Nav3 嘅 back stack 由自訂 Saver 逐個 key 轉字串（見 ui/nav/NavKeys.kt），
# 唔靠 kotlinx-serialization 反射，所以唔使 keep 我哋自己嘅 NavKey。
