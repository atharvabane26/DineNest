package com.dinenest.user.data

import com.dinenest.user.model.Facility
import com.dinenest.user.model.FoodMall

fun FoodMall.toRestroomFacility(): Facility = Facility(
    id = id,
    name = name,
    type = "restroom",
    address = address,
    details = roomDetails,
    price = roomPrice,
    priceUnit = roomPriceUnit,
    capacity = roomCapacity,
    available = restroomOpen,
    latitude = latitude,
    longitude = longitude,
    totalRooms = totalRooms,
    roomsAvailable = roomsAvailable,
    acRoomEnabled = acRoomEnabled,
    nonAcRoomEnabled = nonAcRoomEnabled,
    roomCapacities = roomCapacities,
    mattressAvailable = mattressAvailable,
    mattressPrice = mattressPrice,
    pillowAvailable = pillowAvailable,
    pillowPrice = pillowPrice,
    blanketAvailable = blanketAvailable,
    blanketPrice = blanketPrice,
    acPriceFor2People = acPriceFor2People,
    acPriceFor4People = acPriceFor4People,
    acPriceFor8People = acPriceFor8People,
    nonAcPriceFor2People = nonAcPriceFor2People,
    nonAcPriceFor4People = nonAcPriceFor4People,
    nonAcPriceFor8People = nonAcPriceFor8People,
    acPricePerHour = acPricePerHour,
    nonAcPricePerHour = nonAcPricePerHour,
    photoBase64 = restroomPhotoBase64
)
