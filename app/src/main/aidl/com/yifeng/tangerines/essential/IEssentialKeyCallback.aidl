package com.yifeng.tangerines.essential;

oneway interface IEssentialKeyCallback {
    void onHardwareKeyEvent(int scanCode, boolean isDown, long eventTimeMs);
    void onListenerStateChanged(boolean listening, String devicePath, String detail);
}
