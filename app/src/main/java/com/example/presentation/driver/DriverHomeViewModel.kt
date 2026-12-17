package com.example.presentation.driver

import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.models.DriverOffer
import com.example.data.repository.TarikiRepository
import kotlinx.coroutines.launch

/**
 * يحتفظ بحالة شاشة السائق أثناء التنقل (الإعدادات، الملف الشخصي ...).
 * يعيش ما دامت شاشة "home" داخل الـ back stack، لذلك لا يضيع العرض المعلّق عند الرجوع.
 */
class DriverHomeViewModel : ViewModel() {

    val flowStateHolder = mutableStateOf<DriverFlowState>(DriverFlowState.Dashboard)
    val activeOfferHolder = mutableStateOf<DriverOffer?>(null)
    val activeOfferPriceHolder = mutableStateOf(250)

    /** الحالة التي نعود إليها عند إعادة الاتصال (عرض معلّق أو طلب جارٍ). */
    var pausedState: DriverFlowState? = null

    /** الاستعادة من الخادم تحدث مرة واحدة لكل جلسة. */
    var initialRestoreDone = false

    /** عروض سحبها السائق بنفسه: لا تُعتبر رفضاً من الزبون ولا تظهر لها رسالة. */
    val selfCancelledOfferIds = mutableSetOf<String>()

    fun withdrawOffer(offerId: String) {
        selfCancelledOfferIds.add(offerId)
        viewModelScope.launch { TarikiRepository.rejectDriverOffer(offerId) }
    }
}