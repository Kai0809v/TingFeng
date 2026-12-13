package com.dreamct.tingfeng.ui.settings

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel

class SettingsViewModel : ViewModel() {

    private val _text = MutableLiveData(
        " · 为了更稳定的运行，建议在设置-耗电管理中允许应用后台行为（耗电量并不高）\n"
                + " · 建议开启通知栏常驻增强稳定性（待完成）\n"
                + " · 使用液态玻璃卡片样式时，为避免折叠区卡片循环采样导致严重性能问题，目前暂定折叠区卡片为纯色底色，后续考虑其他办法"
    )

    val text: LiveData<String> = _text
}
