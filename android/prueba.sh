#!/bin/bash
# Lo corre GitHub en un Android simulado.
P=com.crystalclear.crm; MAL=0
adb install -r app/build/outputs/apk/debug/app-debug.apk >/dev/null
adb shell pm grant $P android.permission.POST_NOTIFICATIONS
adb shell mkdir -p /sdcard/Android/data/$P/files
adb push ../ios/Pruebas/capturas/formulario.png /sdcard/Android/data/$P/files/cap.png >/dev/null
adb logcat -c
abrir() {
  adb shell am force-stop $P
  if [ $1 = real ]; then adb shell am start -W -n $P/.MainActivity >/dev/null
  elif [ $1 = captura ]; then adb shell am start -W -n $P/.MainActivity --es demo captura --es captura file:///sdcard/Android/data/$P/files/cap.png >/dev/null; sleep 6
  else adb shell am start -W -n $P/.MainActivity --es demo $1 >/dev/null; fi
  sleep 4
  if adb shell pidof $P >/dev/null; then echo "VIVA:$2"; else echo "SE_CERRO:$2"; MAL=1; fi
  adb exec-out screencap -p > /tmp/$2.png
  python3 -c "
from PIL import Image
m=Image.open('/tmp/$2.png').convert('RGB'); m.thumbnail((1000,1000)); m.save('/tmp/$2.jpg',quality=60)"
  echo "FOTO:$2:$(base64 -w0 /tmp/$2.jpg)"
}
pip install -q pillow 2>/dev/null || pip install -q --break-system-packages pillow
abrir real entrada
for p in hoy cliente completa editar registrar rapido captura clientes compras compra lista mas vacio intro; do abrir $p $p; done
adb shell cmd uimode night yes; for p in hoy cliente registrar lista; do abrir $p ${p}_oscuro; done; adb shell cmd uimode night no
adb shell settings put system font_scale 1.6; for p in hoy cliente registrar compras; do abrir $p ${p}_grande; done; adb shell settings put system font_scale 1.0
adb logcat -d -s AndroidRuntime:E | head -60 | sed 's/^/CRASH /'
./gradlew :app:connectedDebugAndroidTest --console=plain > t.log 2>&1 || MAL=1
grep -E "^e: |FAILED|Tests [0-9]|tests completed|What went wrong|Error:|Exception" -A3 t.log | head -60 | sed 's/^/FLUJO /'
python3 - <<'P' | sed 's/^/FLUJO /'
import glob,re
for f in glob.glob('app/build/outputs/androidTest-results/connected/**/*.xml',recursive=True):
    s=open(f).read()
    for n,b in re.findall(r'<testcase name="(\w+)"[^>]*?(/>|>.*?</testcase>)',s,re.S): print(n,'MAL '+b[:900] if '<failure' in b else 'pasó')
P
exit $MAL
