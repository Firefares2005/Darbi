package com.example

import com.example.data.models.DriverOffer
import com.example.data.models.RideRequest
import com.example.presentation.driver.DriverFlowState
import org.junit.Assert.assertEquals
import org.junit.Test

class DriverOfferTest {

    @Test
    fun `test offer rejection flow state message`() {
        val rideReq = RideRequest(
            id = "ride_123",
            passengerId = "cust_1",
            pickupLat = 36.75,
            pickupLng = 3.05,
            pickupAddress = "Alger",
            destinationLat = 36.76,
            destinationLng = 3.06,
            destinationAddress = "Bab Ezzouar",
            passengerProposedPrice = 300
        )
        val rejectedState = DriverFlowState.OfferRejected(
            rideRequest = rideReq,
            message = "تم رفض عرضك من قبل الزبون"
        )

        assertEquals("ride_123", rejectedState.rideRequest.id)
        assertEquals("تم رفض عرضك من قبل الزبون", rejectedState.message)
    }

    @Test
    fun `test offer pending status model`() {
        val offer = DriverOffer(
            id = "offer_456",
            rideRequestId = "ride_123",
            driverId = "driver_789",
            offeredPrice = 350,
            status = "pending"
        )
        assertEquals("pending", offer.status)
        assertEquals(350, offer.offeredPrice)
    }
}
