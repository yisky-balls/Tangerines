package com.yifeng.tangerines.essential;

import com.yifeng.tangerines.essential.IEssentialKeyCallback;

interface IEssentialKeyMonitor {
    void startMonitoring(int targetScanCode, boolean captureAnyKey, IEssentialKeyCallback callback);
    void updateConfig(int targetScanCode, boolean captureAnyKey);
    void stopMonitoring();
    String getActiveDeviceInfo();
    void destroy();
}
