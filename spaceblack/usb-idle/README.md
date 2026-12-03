# Echo Show 5 USB hub idle delay

On checkers, the zero-delay MUSB root hub repeatedly attempted runtime suspend while an OTG adapter was connected. A two-second idle delay kept automatic suspend enabled and eliminated nearly all high-priority software interrupts in the hardware comparison. This affects the root hub only and does not provide external USB power.

The Magisk late-start service applies the setting once and exits. It acts only on checkers with the observed controller and a zero delay. Disable or remove the echo_usb_idle module in Magisk and reboot to return to the ROM default. For an immediate rollback on the audited build, also restore 0 to /sys/devices/platform/mt_usb/musb-hdrc/usb1/power/autosuspend_delay_ms with rooted debugging.
