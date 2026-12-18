#!/system/bin/sh
# Do not change ro.product.* during early boot.  On this MIUI device changing
# the product identity before system_server finishes booting makes
# MiuiLightsService crash, which triggers RescueParty and a boot loop.
# The profile is applied by service.sh only after sys.boot_completed=1.
exit 0
