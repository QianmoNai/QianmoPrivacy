#!/system/bin/sh
PATH=/system/bin:/system/xbin:/product/bin:$PATH
MODDIR=${0%/*}
PREF=/data/user/0/local.qianmo.privacy/shared_prefs/lab.xml
CONF="$MODDIR/profile.conf"
ORIG="$MODDIR/originals.conf"
rp() {
  if [ -x /product/bin/resetprop ]; then /product/bin/resetprop "$@"
  elif [ -x /data/adb/magisk/magisk ]; then /data/adb/magisk/magisk resetprop "$@"
  else resetprop "$@"; fi
}

restore_identity() {
  for prop in ro.build.fingerprint ro.bootimage.build.fingerprint ro.vendor.build.fingerprint \
    ro.system.build.fingerprint ro.system_ext.build.fingerprint \
    ro.product.build.fingerprint ro.odm.build.fingerprint; do
    rp "$prop" "$o_fingerprint"
  done
  rp ro.build.id "$o_build_id"
  rp ro.build.display.id "$o_display_id"
  rp ro.build.version.incremental "$o_incremental"
  rp ro.build.version.security_patch "$o_security_patch"
  rp ro.product.board "$o_board"
  rp ro.build.flavor "${o_device}-user"
  rp ro.build.description "${o_device}-user 11 ${o_build_id} ${o_incremental} release-keys"
}

restore_products() {
  rp ro.product.model "$o_model"
  rp ro.product.manufacturer "$o_manufacturer"
  rp ro.product.brand "$o_brand"
  rp ro.product.device "$o_device"
  rp ro.product.name "$o_product"
  rp ro.build.product "$o_product"
  for part in system system_ext vendor odm; do
    rp "ro.product.${part}.brand" "$o_brand"
    rp "ro.product.${part}.manufacturer" "$o_manufacturer"
    rp "ro.product.${part}.model" "$o_model"
    rp "ro.product.${part}.device" "$o_device"
    rp "ro.product.${part}.name" "$o_product"
  done
}

ONCE=0
[ "$1" = "--once" ] && ONCE=1

o_model="Redmi K20 Pro"; o_manufacturer="Xiaomi"; o_brand="Xiaomi"
o_device="raphael"; o_product="raphael"; o_timezone="America/New_York"
o_fingerprint="Xiaomi/raphael/raphael:11/RKQ1.200826.002/V12.5.6.0.RFKCNXM:user/release-keys"
o_build_id="RKQ1.200826.002"
o_display_id="RKQ1.200826.002 test-keys"
o_incremental="V12.5.6.0.RFKCNXM"
o_security_patch="2021-10-01"
o_board="raphael"
if [ -f "$ORIG" ]; then
  while IFS='=' read -r k v; do
    case "$k" in
      model) o_model="$v" ;;
      manufacturer) o_manufacturer="$v" ;;
      brand) o_brand="$v" ;;
      device) o_device="$v" ;;
      product) o_product="$v" ;;
      timezone) o_timezone="$v" ;;
      fingerprint) o_fingerprint="$v" ;;
      build_id) o_build_id="$v" ;;
      display_id) o_display_id="$v" ;;
      incremental) o_incremental="$v" ;;
      security_patch) o_security_patch="$v" ;;
      board) o_board="$v" ;;
    esac
  done < "$ORIG"
fi

# Applying ro.product.* before system_server finishes booting crashes
# MiuiLightsService on this MIUI build and causes a boot loop. Wait until the
# system has completed booting, then apply the profile.
while [ "$(getprop sys.boot_completed)" != "1" ]; do
  sleep 2
done
sleep 5
log -t QianmoGlobal "boot completed; applying deferred device profile"

last=''
while true; do
  if [ -r "$PREF" ]; then
    sig=$(stat -c '%Y-%s' "$PREF" 2>/dev/null)
    if [ -n "$sig" ] && [ "$sig" != "$last" ]; then
      master=$(sed -n 's/.*<boolean name="master" value="\([^"]*\)".*/\1/p' "$PREF" | head -n 1)
      model_on=$(sed -n 's/.*<boolean name="model" value="\([^"]*\)".*/\1/p' "$PREF" | head -n 1)
      zone_on=$(sed -n 's/.*<boolean name="zone" value="\([^"]*\)".*/\1/p' "$PREF" | head -n 1)
      model=$(sed -n 's/.*<string name="choice0">\(.*\)<\/string>.*/\1/p' "$PREF" | head -n 1)
      manufacturer=$(sed -n 's/.*<string name="maker">\(.*\)<\/string>.*/\1/p' "$PREF" | head -n 1)
      brand=$(sed -n 's/.*<string name="brand">\(.*\)<\/string>.*/\1/p' "$PREF" | head -n 1)
      device=$(sed -n 's/.*<string name="device">\(.*\)<\/string>.*/\1/p' "$PREF" | head -n 1)
      product=$(sed -n 's/.*<string name="product">\(.*\)<\/string>.*/\1/p' "$PREF" | head -n 1)
      timezone=$(sed -n 's/.*<string name="choice1">\(.*\)<\/string>.*/\1/p' "$PREF" | head -n 1)
      [ -z "$master" ] && master=true
      [ -z "$model_on" ] && model_on=true
      [ -z "$zone_on" ] && zone_on=true
      if [ -n "$model" ] && [ -n "$timezone" ]; then
        last="$sig"
        id_fp=''; id_build_id=''; id_display_id=''; id_incremental=''
        id_security_patch=''; id_board=''
        case "$model" in
          "Pixel 4")
            id_fp="google/flame/flame:11/RQ3A.211001.001/7641976:user/release-keys"
            id_build_id="RQ3A.211001.001"
            id_display_id="RQ3A.211001.001"
            id_incremental="7641976"
            id_security_patch="2021-10-05"
            id_board="flame"
            ;;
          "Qianmo Lab One")
            id_fp="qianmo/lab_one/lab_one:11/LAB1.211001.001/1:user/release-keys"
            id_build_id="LAB1.211001.001"
            id_display_id="LAB1.211001.001"
            id_incremental="1"
            id_security_patch="2021-10-05"
            id_board="lab_one"
            ;;
          "Qianmo Lab Mini")
            id_fp="qianmo/lab_mini/lab_mini:11/LAB2.211001.001/2:user/release-keys"
            id_build_id="LAB2.211001.001"
            id_display_id="LAB2.211001.001"
            id_incremental="2"
            id_security_patch="2021-10-05"
            id_board="lab_mini"
            ;;
          "Qianmo Lab Pad")
            id_fp="qianmo/lab_pad/lab_pad:11/LAB3.211001.001/3:user/release-keys"
            id_build_id="LAB3.211001.001"
            id_display_id="LAB3.211001.001"
            id_incremental="3"
            id_security_patch="2021-10-05"
            id_board="lab_pad"
            ;;
        esac
        {
          printf 'master=%s\n' "$master"
          printf 'model_on=%s\n' "$model_on"
          printf 'zone_on=%s\n' "$zone_on"
          printf 'model=%s\n' "$model"
          printf 'manufacturer=%s\n' "$manufacturer"
          printf 'brand=%s\n' "$brand"
          printf 'device=%s\n' "$device"
          printf 'product=%s\n' "$product"
          printf 'timezone=%s\n' "$timezone"
          printf 'fingerprint=%s\n' "$id_fp"
          printf 'build_id=%s\n' "$id_build_id"
          printf 'display_id=%s\n' "$id_display_id"
          printf 'incremental=%s\n' "$id_incremental"
          printf 'security_patch=%s\n' "$id_security_patch"
          printf 'board=%s\n' "$id_board"
        } > "$CONF.tmp" && mv "$CONF.tmp" "$CONF"
        if [ "$master" = "true" ] && [ "$model_on" = "true" ]; then
          rp ro.product.model "$model"
          rp ro.product.manufacturer "$manufacturer"
          rp ro.product.brand "$brand"
          rp ro.product.device "$device"
          rp ro.product.name "$product"
          rp ro.build.product "$product"
          for part in system system_ext vendor odm; do
            rp "ro.product.${part}.brand" "$brand"
            rp "ro.product.${part}.manufacturer" "$manufacturer"
            rp "ro.product.${part}.model" "$model"
            rp "ro.product.${part}.device" "$device"
            rp "ro.product.${part}.name" "$product"
          done
          if [ -n "$id_fp" ]; then
            for prop in ro.build.fingerprint ro.bootimage.build.fingerprint \
              ro.vendor.build.fingerprint ro.system.build.fingerprint \
              ro.system_ext.build.fingerprint ro.product.build.fingerprint \
              ro.odm.build.fingerprint; do
              rp "$prop" "$id_fp"
            done
            rp ro.build.id "$id_build_id"
            rp ro.build.display.id "$id_display_id"
            rp ro.build.version.incremental "$id_incremental"
            rp ro.build.version.security_patch "$id_security_patch"
            rp ro.product.board "$id_board"
            rp ro.build.flavor "${device}-user"
            rp ro.build.description "${device}-user 11 ${id_build_id} ${id_incremental} release-keys"
          else
            restore_identity
          fi
        else
          restore_products
          restore_identity
        fi
        if [ "$master" = "true" ] && [ "$zone_on" = "true" ]; then
          rp persist.sys.timezone "$timezone"
        else
          rp persist.sys.timezone "$o_timezone"
        fi
        log -t QianmoGlobal "profile applied: model=$model master=$master tz=$timezone identity=$([ -n "$id_fp" ] && echo on || echo off)"
      fi
    fi
  fi
  [ "$ONCE" = "1" ] && exit 0
  sleep 10
done
