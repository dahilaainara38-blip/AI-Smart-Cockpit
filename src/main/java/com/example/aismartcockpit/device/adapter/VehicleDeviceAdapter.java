package com.example.aismartcockpit.device.adapter;

import com.example.aismartcockpit.device.model.DeviceCommand;
import com.example.aismartcockpit.device.model.DeviceResult;

public interface VehicleDeviceAdapter {

	DeviceResult getDeviceStatus(String vehicleId);

	DeviceResult executeCommand(String vehicleId, DeviceCommand command);
}
