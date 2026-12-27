# Goat Account in a custom ROM

Installed as a system app, Goat Account gets its own row on the main Settings page.
A normal install only appears under Passwords & accounts.

Use the release APK from the "Build Goat Account APK" workflow, renamed to `GoatAccount.apk`.

## Building the ROM from source
Copy `Android.bp` and `GoatAccount.apk` to `packages/apps/GoatAccount/`, then add
`PRODUCT_PACKAGES += GoatAccount` to the device makefile.

## Editing an existing ROM image
Place the APK at `/product/app/GoatAccount/GoatAccount.apk`
(folder permissions 755, file 644, owner root).
