package com.example.androidapp.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource


data class DeviceLocation(
    val latitude: Double,
    val longitude: Double
)


class DeviceLocationRepository(
    private val context: Context
) {

    private val fusedLocationClient =
        LocationServices.getFusedLocationProviderClient(context)


    fun getCurrentLocation(
        onResult: (Result<DeviceLocation>) -> Unit
    ) {

        val fineGranted =
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED


        val coarseGranted =
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED


        if (!fineGranted && !coarseGranted) {

            onResult(
                Result.failure(
                    SecurityException(
                        "Location permission has not been granted."
                    )
                )
            )

            return
        }


        try {

            val cancellationTokenSource =
                CancellationTokenSource()


            fusedLocationClient
                .getCurrentLocation(
                    if (fineGranted) {
                        Priority.PRIORITY_HIGH_ACCURACY
                    } else {
                        Priority.PRIORITY_BALANCED_POWER_ACCURACY
                    },
                    cancellationTokenSource.token
                )
                .addOnSuccessListener { location ->

                    if (location != null) {

                        onResult(
                            Result.success(
                                DeviceLocation(
                                    latitude = location.latitude,
                                    longitude = location.longitude
                                )
                            )
                        )

                    } else {

                        onResult(
                            Result.failure(
                                Exception(
                                    "Current location is unavailable. Make sure location is enabled."
                                )
                            )
                        )
                    }
                }
                .addOnFailureListener { exception ->

                    onResult(
                        Result.failure(exception)
                    )
                }

        } catch (exception: SecurityException) {

            onResult(
                Result.failure(exception)
            )
        }
    }
}