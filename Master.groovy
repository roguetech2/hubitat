/***********************************************************************************************************************
*
*  Copyright (C) 2026 roguetech
*
*  License:
*  This program is free software: you can redistribute it and/or modify it under the terms of the GNU
*  General Public License as published by the Free Software Foundation, either version 3 of the License, or
*  (at your option) any later version.
*
*  This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even the
*  implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License
*  <http://www.gnu.org/licenses/> for more details.
*
*  Name: Master
*  Source: https://github.com/roguetech2/hubitat/edit/master/Master.groovy
*  Version: 0.4.2.2
*
***********************************************************************************************************************/

// Allow time units of seconds/minutes/hours? How to switch between?
// Change 'color temperature' to 'CCT (color temperature)' with incomplete, and just 'CCT' with complete
// Make sure brightness/color works without device "action"
// Make sure mode works without any output device or device "action"
// Clarify device action in UI as changing device state. Put brightness/temp/color/colorCycle inside a section with it?
// Add system functions (reboot, shutdown [with warning], etc[?])
// With time offsetting (to stagger apps triggering simultaneously), use random numbers
// Review time offsets to make sure they do whatever was intended (specifically, setStopSchedule increments 1 day, but might should be 1.5s like setStartSchedule?)
// With schedule activeAtStart, but becomes active, what should happen at stop including with mode etc.? If people are not home when it starts, and people arrive home, should stop do nothing for both device states and mode?
// Clean up sensor entry points, separate scheduled functions from non-scheduled functions
// Add warnings for zero value brightness, hue, and sat
// Set direction selection options to use inputed values (rather than "90, 91, 92 ... 270, 271, 272")
// CHange sensor to use color picker like pico and groovy (maybe?)
// Enhance/complete formComplete checks
// In schedule, if no output device selected, Mode is Advanced option. Need to say to select device or to enable advanced
// Deal with sensor's buildSensorMap for repeated capabilities (ie Signal Strength (lqi) and Signal Strength (rssi))
// FIx resume schedule to turn off (or else change the option to just resume)
// Make CONSTs options in UI
// Create device update function (espceially for brightness, temp, etc) that checks capabaility (see getDeviceLevelSingleChange) (and with getDeviceLevelSingleChange, ignore capabilities - add values to levels map)
// Add support for Light capabilty (on/off) in addition to switch (perhaps same for switchlevel vs setColor(level) and/or volume)
// Have UI check output devices for fans, split them to new setting, and present fan levels rather than brightness
// Need infotips for if Advanced is off, but field shows due to something entered, if there are other fields not displayed (particularly days, includeDates and excludeDates)

// *** Big things ***
// Finish standardizing UI
// Try to move UI to parent?
// Combine similiar functions between apps where possible

// Add tooltips for use-cases with apps
// Make tooltip random, like a 'Tip of the day'?

/***********************************************************************************************************************
*
*  Speech device is set as "speechSynthesis". The device capability must be set in the driver, or change this to
*  "voice".
*
***********************************************************************************************************************/

definition(
    name: 'Master',
    namespace: 'master',
    singleInstance: true,
    author: 'roguetech',
    description: 'Parent app for automation suite',
    category: 'Convenience',
    importUrl: 'https://raw.githubusercontent.com/roguetech2/hubitat/master/Master.groovy',
    iconUrl: 'http://cdn.device-icons.smartthings.com/home2-icn@2x.png',
    iconX2Url: 'http://cdn.device-icons.smartthings.com/home2-icn@2x.png'
)


infoIcon = '<img src="http://emily-john.love/icons/information.png" width=20 height=20>'
errorIcon = '<img src="http://emily-john.love/icons/error.png" width=20 height=20>'
warningIcon = '<img src="http://emily-john.love/icons/warning.png" width=20 height=20>'
moreOptions = ' (click for more options)'
expandText = ' (Click to expand/collapse)'

// logLevel sets number of log messages
// 0 for none
// 1 for errors only
// 2 for warnings + errors
// 3 for info + errors + warnings
// 4 for trace + info + errors + warnings
// 5 for debug + trace + info + errors + warnings
def getLogLevel(){
    return 5
}

def displayLabel(text, width = 12){
    if(!text) return
    paragraph('<div style="background-color:#DCDCDC"><b>' + text + '</b></div>', width:width)
}

def displayInfo(text, noDisplayIcon = null, width=12){
    if(!text) return
    if(noDisplayIcon) paragraph('<div style="background-color:AliceBlue">' + text + '</div>', width:width)
    if(!noDisplayIcon) paragraph('<div style="background-color:AliceBlue">' + infoIcon + ' ' + text + '</div>', width:width)
    helpTip = ''
}

def displayError(text, noDisplayIcon = null, width=12){
    if(!text) return
    if(noDisplayIcon) paragraph('<div style="background-color:Bisque">' + text + '</div>', width:width)
    if(!noDisplayIcon) paragraph('<div style="background-color:Bisque">' + errorIcon  + ' ' + text + '</div>', width:width)
    errorMessage = ''
}

def displayWarning(text, noDisplayIcon = null, width=12){
    if(!text) return
    if(noDisplayIcon) paragraph('<div style="background-color:LemonChiffon">' + text + '</div>', width:width)
    if(!noDisplayIcon) paragraph('<div style="background-color:LemonChiffon">' + warningIcon  + ' ' + text + '</div>', width:width)
    warningMessage = ''
}

def highlightText(text, width=12){
    if(!text) return
    return '<div style="background-color:Wheat">' + text + '</div>'
}

preferences {
    page(name: 'mainPage', install: true, uninstall: true){
        section(){
            getAppCounts()
            if(!atomicState?.masterInstalled) displayInfo ('Click "Done" to save.')

            if(!allDevices) displayAllDevicesOption()
            displayHiRezHue()
        }
        displayHideTips()
        displaySchedules()
        displaySensors()
        displayPicos()
        displayMagicCubes()
        displayContactSensors()
        displayPresence()
        if(allDevices) displayAllDevicesOption()
    }
}

def getAppCounts(){
    scheduleCount = 0
    presenceCount = 0
    picoCount = 0
    magicCubeCount = 0
    contactCount = 0
    sensorCount = 0
// THese need to be CONST
    childApps.each {Child->
        if(Child.label){
            if(Child.label.startsWith('Schedule - ')) scheduleCount++
            if(Child.label.startsWith('Presence - ')) presenceCount++
            if(Child.label.startsWith('Pico - ')) picoCount++
            if(Child.label.startsWith('MagicCube - ')) magicCubeCount++
            if(Child.label.startsWith('Contact - ')) contactCount++
            if(Child.label.startsWith('Sensor - ')) sensorCount++
        }
    }
}

def displayAllDevicesOption(){
    fieldName = 'allDevices'
    fieldTitle = 'Select all devices:'
    if(allDevices){
        section(){
            displayInfo('All devices should be selected. This is used to make the app suite of easier to use, but is not required. You can deselect any devices that are never used and/or any virtual devices.')
            input name: fieldName, title: fieldTitle, type: 'capability.*', multiple: true, filter:true, width:12, submitOnChange:true
        }
    }
    if(!allDevices) {
        
    input name: fieldName, title: fieldTitle, type: 'capability.*', multiple: true, filter:true, width:12, submitOnChange:true
    displayInfo('Select all devices ("Toggle All On"). This is used to make the app suite of easier to use, but is not required. You can deselect any devices that are never used and/or any virtual devices.')
    }
}

def displayHiRezHue(){
    input name: 'hiRezHue', type: 'bool', title: 'Enable Hue in degrees (0-360)', defaultValue: false, submitOnChange:true
    displayInfo('Select if light devices have been set to degrees. Leave unselected by default, but failure to match device settings may result in hue settings not working correctly.')
}

def displayHideTips(){
    section(){
        fieldName = 'hideTips'
        fieldTitle = 'Hide tips'
        input name: fieldName, title: fieldTitle, type: 'bool', submitOnChange:true
    }
}

def displaySchedules(){
    title = 'Click to add a <b>schedule</b>'
    if(scheduleCount != 0) title = 'Click to add or edit <b>schedules</b> (' + scheduleCount + ' total)'

        displayScheduleTip()
    section(hideable: true, hidden: true, title) {
        app(name: 'childApps', appName: 'Master - Time', namespace: 'master', title: 'New Schedule', multiple: true)
    }
}

def displayPicos(){
    section(){
        displayPicoTip()
        title = 'Click to add '
        if(picoCount == 0) title += 'a <b>Pico</b>'
        if(picoCount != 0) title += 'or edit <b>Picos</b> (' + picoCount + ' total)'
        section(hideable: true, hidden: true, title) {
            app(name: 'childApps', appName: 'Master - Pico', namespace: 'master', title: 'New Pico', multiple: true)
        }
    }
}

def displayMagicCubes(){
    section(){
        displayMagicCubeTip()
        title = 'Click to add '
        if(magicCubeCount == 0) title += 'a <b>MagicCube</b>'
        if(magicCubeCount != 0) title += 'or edit <b>MagicCubes</b> (' + magicCubeCount + ' total)'
        section(hideable: true, hidden: true, title) {
            app(name: 'childApps', appName: 'Master - MagicCube', namespace: 'master', title: 'New MagicCube', multiple: true)
        }
    }
}

def displaySensors(){
    section(){
        title = 'Click to add '
        if(sensorCount == 0) title += 'a <b>Sensor</b>'
        if(sensorCount != 0) title += 'or edit <b>sensors</b> (' + sensorCount + ' total)'
        section(hideable: true, hidden: true, title) {
            app(name: 'childApps', appName: 'Master - Sensor', namespace: 'master', title: 'New Sensor', multiple: true)
        }
    }
}
def displayContactSensors(){
    section(){
        title = 'Click to add '
        if(contactCount == 0) title += 'a <b>contact/door sensor</b>'
        if(contactCount != 0) title += "or edit <b>contact/door sensors</b> ($contactCount total)"
        section(hideable: true, hidden: true, title) {
            app(name: 'childApps', appName: 'Master - Contact', namespace: 'master', title: 'New Contact Sensor', multiple: true)
        }
    }
}

def displayPresence(){
    section(){
        title = 'Click to add '
        if(presenceCount == 0) {
            title += 'a <b>presence</b> setting'
        } else {
            title += "or edit <b>presence</b> settings ($presenceCount total)"
        }
        section(hideable: true, hidden: true, title) {
            app(name: 'childApps', appName: 'Master - Presence', namespace: 'master', title: 'New Presence', multiple: true)
        }
    }
}

/*
if(notificationDevice && people){
section(""){
def i = 0
people.each{
i++
paragraph "<div style=\"background-color:BurlyWood\"><b> Sing Happy Birthday for $it:</b></div>"
if(i == 1) paragraph "This sets Google Home to sing Happy Birthday on the individual's birthday between the times entered, a few minutes after they (or a few minutes after the start time, if they're already home). It can be set to wait for everyone to be home before singing."
if(!settings["happyBDay$i"]){
input "happyBDay${i}", "bool", title: "Do not sing Happy Birthday for $it? Click to sing.", submitOnChange:true
} else {
input "happyBDay${i}", "bool", title: "Sing Happy Birthday for $it? Click to not sing.", submitOnChange:true
}
if(settings["happyBDay$i"]){
input "dateBDay${i}", "date", title: "Enter birthday date for $it."
if(!settings["bDayEveryone$i"]){
input "bDayEveryone${i}", "bool", title: "Sing regardless of who else is home. Click to only sing with everyone.", submitOnChange:true
} else {
input "bDayEveryone${i}", "bool", title: "Only sing when everyone is home. Click to sing regardless who's home.", submitOnChange:true
}
input "timeStart", "time", title: "Only sing between start time", required: true, width: 6, submitOnChange:true
input "timeStop", "time", title: "and stop time", required: true, width: 6, submitOnChange:true
}
}

}
}
*/


/* ************************************************************************ */
/*                                                                          */
/*                      End display functions.                              */
/*                                                                          */
/* ************************************************************************ */

/* ************************************************************************ */
/*                                                                          */
/*                      End display functions.                              */
/*                                                                          */
/* ************************************************************************ */

/* ************************************************************************ */
/*                                                                          */
/*                      End display functions.                              */
/*                                                                          */
/* ************************************************************************ */

/* ************************************************************************ */
/*                                                                          */
/*                      End display functions.                              */
/*                                                                          */
/* ************************************************************************ */

/* ************************************************************************ */
/*                                                                          */
/*                      End display functions.                              */
/*                                                                          */
/* ************************************************************************ */

def installed() {
    atomicState.masterInstalled = true
    initialize()
}

def updated() {
    initialize()
}

def initialize() {
    deviceRefreshSchedule()
    atomicState.remove('nonSchedule')
    atomicState.remove('nonScheduleEvents')
    atomicState.remove('priorEvents')
    atomicState.remove('schedule')
    atomicState.remove('state')
    atomicState.remove('stateChangeApp')
}

// Returns true if level value is either valid or null
def validateLevel(value, appLabel = app.label){
    if(!value) return true
    value = value as int
    if(value < 1) return false
    if(value > 100) return false
    return true
}
// Returns true if level value is either valid or null
def validateLevels(value, levelType, appLabel = app.label){
    if(!value) return true 
    if(levelType == 'brightness' || levelType == 'saturation') return validateLevel(value, appLabel)
    if(levelType == 'colorTemperature') return validateColorTemperature(value, appLabel)
    if(levelType == 'hue') return validateHue(value, appLabel)
    return false
}

// Returns true if color temperature value is either valid or null
def validateColorTemperature(value, appLabel = app.label){
    if(!value) return true
        value = value as int
            if(value < CONSTMinimumColorTemperature()) return false
            if(value > CONSTMaximumColorTemperature()) return false
            return true
}


// Returns true if hue value is either valid or null
def validateHue(value, appLabel = app.label){
    if(!value) return true
    value = value as int
    if(value < 1) return false

    if(value > 360) return false
    return true
}

// Returns true if saturation value is either valid or null
def validateSaturation(value, appLabel = app.label){
    if(!value) return true
    value = value as int
        if(value < 1) return false
        if(value > 100) return false
        return true
}

def validateMultiplier(value, appLabel = app.label){
    if(value){
        if(value < 1 || value > 100){
            putLog(new Exception(), 'error', 'Multiplier ' + value + 'is not valid', appLabel)
            return
        }
    }
    return value
}













































def checkIsDimmable(singleDevice, appLabel = app.label){
    if(!singleDevice) return
    if(!checkIsFan(singleDevice, appLabel)) return singleDevice.hasCapability('SwitchLevel')
    return singleDevice.hasCapability('FanControl')
}

def checkIsColorTemperature(singleDevice, appLabel = app.label){
    if(singleDevice) return singleDevice.hasCapability('ColorTemperature')
}

def checkIsColor(singleDevice, appLabel = app.label){
    if(singleDevice) return singleDevice.hasCapability('ColorControl')
}
// Used by child apps to determine if UI shows dim/brighten, color temperature or color options
def checkIsDimmableMulti(multiDevice, appLabel = app.label){
    if(!multiDevice) return
    multiDevice.any{singleDevice->
        if(checkIsDimmable(singleDevice, appLabel)) return true
    }
}
def checkIsColorTemperatureMulti(multiDevice, appLabel = app.label){
    if(!multiDevice) return
    multiDevice.any{singleDevice->
        if(checkIsColorTemperature(singleDevice, appLabel)) return true
    }
}
def checkIsColorMulti(multiDevice, appLabel = app.label){
    if(!multiDevice) return
    multiDevice.any{singleDevice->
        if(checkIsColor(singleDevice, appLabel)) return true
    }
}

def checkIsFan(singleDevice, appLabel = app.label){
    if(singleDevice) return singleDevice.hasCapability('FanControl')
}
// Test actual state of a single switch
def checkIsOn(singleDevice, appLabel = app.label){
    if(!singleDevice) return
    if(!singleDevice.hasCapability('Switch')) return
    if(singleDevice.currentValue('switch') == 'on') return true
    return false
}

// Test actual states of multiple switches
// Returns true is any are on
def checkAnyOnMulti(multiDevice, appLabel = app.label){
    if(!multiDevice) return false
    return multiDevice.any { singleDevice ->
        singleDevice.hasCapability('Switch') && singleDevice.currentValue('switch') == 'on'
    }
}

def checkAnyPeopleHome(multiDevice, appLabel = app.label){
    if(!multiDevice) return true
    return multiDevice.any{singleDevice->
        singleDevice.hasCapability('Presence') && singleDevice.currentValue('presence') == 'present'
    }
}

def checkAllPeopleNotHome(multiDevice, appLabel = app.label){
    if(!multiDevice) return true
    returnValue = true
    multiDevice.any { singleDevice ->
        if(singleDevice.hasCapability('Presence') && singleDevice.currentValue('presence') == 'present') returnValue = false
    }
    return returnValue
}

// hiRezHue is currently boolean global option in master
// It should allow setting it for specific devices
// Possibly could automate:
//  Loop through all devices used in any schedule, store device.currentHue
//  Store current state (on/off) of device
//  Set device currentHue to 360
//  Check if devic.currentHue reports 100
//  Set device hiRezHue
//  Set device currentHue to stored value
//  Set device state to stored value
def settingHiRezHue(appLabel = app.label){
    return settings['hiRezHue']
}

// Minimum incremental cycle for an "active" schedule (people home, right mode, device is on)
// Must be greater than CONSTDeviceActionDelayMillis * 4, or else app won't complete fast enough
def CONSTScheduleMinimumActiveFrequencyMilli() { return 4000 }
// Minimum incremental cycle for an "inactive" schedule
// Should be longer than CONSTScheduleMinimumActiveFrequencyMilli
// Must be greater than CONSTDeviceActionDelayMillis * 4, or else app won't complete fast enough
def CONSTScheduleMinimumInactiveFrequencyMilli() { return 30000 }
def CONSTScheduleMaximumIncrements() { return 300 }
def CONSTDayInMilli() { return 86400000 }
def CONSTHourInMilli() { return 3600000 }
def CONSTMinuteInMilli() { return 60000 }
def CONSTDeviceActionDelayMillis() { return 100 }       // Wait time between actions on same device
def CONSTProgressiveDimmingDelayTimeMillis() { return 750 }
def CONSTPushDimmingTotalSteps() { return 10 }
def CONSTHoldDimmingTotalSteps() { return 15 }
def CONSTDeviceDefaultBrightness() { return 100 }
def CONSTDeviceDefaultColorTemperature() { return 3250 }
def CONSTMinimumColorTemperature() { return 1800 }
def CONSTMaximumColorTemperature() { return 6500 }
// Tolerances are amount difference required to apply change
def CONSTBrightnessTolerance() { return 0 }
def CONSTHueTolerance() { return 4 }		//Should be at least 4, due to potential conversion from 360 to 100 and back
def CONSTSaturationTolerance() { return 0 }
def CONSTColorTemperatureTolerance() { return 25 }
def CONSTExpectedEventMilli(){ return 5000}
def CONSTEnableDeviceRefreshSchedule(){ return true}   // Whether to run device refresh
def CONSTDeviceRefreshScheduleMilli(){ return 120000}   // Frequency of schedule to refresh state data for all Parent devices

def getTimeOfDayInMillis(time, appLabel = app.label){
    if(!time) return
    if(time < CONSTDayInMilli()) return time
    def cal = Calendar.getInstance(location.timeZone)
    cal.setTimeInMillis(time as Long)
    cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
    return time - cal.getTimeInMillis()
}

def getDatetimeFromTimeInMillis(time, appLabel = app.label){
    if(!time) return
    def cal = Calendar.getInstance(location.timeZone)
    cal.setTimeInMillis(now())
    cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
    return time + cal.getTimeInMillis()
}

// Returns app name with app title prepended
// needs to be fixed to have explicit prefixes
// Not sure what it's doing
// appLabel is actual user-provided name
// appTitle is "time", "pico", etc.
def appendChildAppTitle(appLabel, appTitle){
    def titleString = appTitle + ' - '
    // regionMatches(case insensitive, starting offset, comparison string, comparison offset, length)
    // Hubitat groovy does not support startsWithIgnoreCase (not sure of startsWith)
    if(appLabel.regionMatches(true, 0, appTitle + ' - ', 0, (appTitle + ' - ').length())) return appLabel
    if(appLabel.regionMatches(true, 0, appTitle + ' ', 0, (appTitle + ' ').length())) return appTitle + ' - ' + appLabel.substring(appTitle.length() + 1).trim()
    return appTitle + ' - ' + appLabel
}

def getDeviceList(){
    return allDevices
}




// ***************************************************************************** 
// * Perform actions                                                           *
// *****************************************************************************


// Checks if hue bridge, and refreshes the bridge + all devices not on it
// Could potentially add other support for other systems if they work similiarly (IKEA, Lutron, Aqara/Mi?)
def deviceRefreshSchedule(){
    if(!CONSTEnableDeviceRefreshSchedule()) return

    runInMillis(CONSTDeviceRefreshScheduleMilli(), 'deviceRefreshSchedule', [:])

    if(!settings['allDevices']) return

    def bridgeAppIds = []

    settings['allDevices'].each { singleDevice ->
        if(singleDevice.getTypeName() == 'hueBridge') {
            singleDevice.refresh()
            bridgeAppIds << singleDevice.getParentAppId()
        }
    }

    settings['allDevices'].each { singleDevice ->
        if(!singleDevice.hasCommand('refresh')) return
        if(!singleDevice.hasCapability('Switch')) return
        if(singleDevice.getTypeName() == 'hueBridge') return
        if(bridgeAppIds.contains(singleDevice.getParentAppId())) return
        singleDevice.refresh()
    }
}

// Should be added to Table
// Lock or unlock a group of locks
def setLockMulti(multiDevice, action, appLabel = app.label){
    if(!multiDevice) return
    multiDevice.each{singleDevice->
        setLockSingle(singleDevice, action, appLabel)
    }
}

// Lock or unlock a single lock
def setLockSingle(singleDevice, action, appLabel = app.label){
    if(action == 'lock') singleDevice.lock()        // With locks, don't use currentValue, just send command
    if(action == 'unlock') singleDevice.unlock()
    putLog(new Exception(), 'info', '[' + singleDevice + '] ' + action + 'ed ', appLabel)
}

def setDevicesMulti(changes, appType, appId, force = false, appLabel = app.label){
    if(!changes) return
    if(appType in ['pico', 'cube']) force = true
    def changed = [:]
    changes.each{change->
        setDeviceSingle(change.device, change.state, change.levels, appType, appId, force, appLabel, change.isResume)
     }
}

def setDeviceSingle(singleDevice, newState, newLevels, appType, appId, force, appLabel = app.label, isResume = false){
    if(!singleDevice) return
    def sent = [:]
    def overrides = [:]
    def levels = getPlainLevels(newLevels)
    def currentState = singleDevice.currentValue('Switch')
    if(currentState != 'on' && currentState != 'off') currentState = null
    if(appType != 'schedule' && !isResume) overrides = levels 	// Pico, cube and sensor levels override schedules.
    // When turning on, include any levels already in the tables
    if(newState == 'on' && currentState != 'on') levels = combineLevels(getTableLevels(singleDevice.id), levels)
    if(newState && singleDevice.hasCapability('Switch')){
        if(newState == 'on') singleDevice.on()		// Turn it on/off regardless of prior state
        if(newState == 'off') singleDevice.off()
        if(newState != currentState){
            def switchedOn = false
            if(currentState == 'off') switchedOn = true
            recordSent(singleDevice.id, [state: newState], appType, appId, switchedOn)
            pauseActions()
            sent.state = newState
            putLog(new Exception(), 'trace', 'Turned [' + singleDevice + '] ' + newState + '.', appLabel)
        }
    }

    // Only set levels on a switch that is on or being turned on, since setting a level can turn it on
    if(newState == 'off') return
    sendDeviceLevels(singleDevice, levels, newState, appType, appId, force, appLabel, overrides)
}

// levels are plain values, with hue in 0-360
def sendDeviceLevels(singleDevice, levels, newState, appType, appId, force, appLabel = app.label, overrides = [:]){
    def sent = [:]
    if(!levels) return
    if(!newState) return            // Use newState because currentValue('switch') may lag (not sure)
    def hasColor = false
    if(levels.hue) hasColor = true
    if(levels.saturation) hasColor = true
    if(!singleDevice.hasCapability('ColorControl')) hasColor = false
    def setColor = false
    if(hasColor){
        if(levels.hue && checkLevelDifferent(levels.hue, getCurrentLevelFromDevice(singleDevice, 'hue', appLabel), 'hue')) setColor = true
        if(levels.saturation && checkLevelDifferent(levels.saturation, getCurrentLevelFromDevice(singleDevice, 'saturation', appLabel), 'saturation')) setColor = true
    }

    def hasBrightness = false
    if(levels.brightness) hasBrightness = true
    if(!singleDevice.hasCapability('SwitchLevel') && !singleDevice.hasCapability('FanControl')) hasBrightness = false
    def setBrightness = false
    if(hasBrightness){
        if(force) setBrightness = true
        if(checkLevelDifferent(levels.brightness, getCurrentLevelFromDevice(singleDevice, 'brightness', appLabel), 'brightness')) setBrightness = true
    }
    
    def hasColorTemperature = false
    if(levels.colorTemperature) hasColorTemperature = true
    if(setColor) hasColorTemperature = false
    if(singleDevice.hasCapability('ColorTemperature')) hasColorTemperature = false
    if(hasColorTemperature){
        if(force) setColorTemperature = true
        if(checkLevelDifferent(levels.colorTemperature, getCurrentLevelFromDevice(singleDevice, 'colorTemperature', appLabel), 'colorTemperature')) setColorTemperature = true
    }
    // Recorded before the commands, so a schedule reacting to the change already sees the override
    if(overrides) mergeMapToTableSingle(singleDevice, 'nonSchedule', overrides, appLabel)

    // recordSent is called before each command, so the resulting event isn't captured as a manual change
    if(setColor){
        def hueLevel = levels.hue
        if(!hueLevel) hueLevel = getCurrentLevelFromDevice(singleDevice, 'hue', appLabel)
        def saturationLevel = levels.saturation
        if(!saturationLevel) saturationLevel = singleDevice.currentValue('saturation')
        def brightnessLevel = levels.brightness
        if(!brightnessLevel) brightnessLevel = singleDevice.currentValue('level')
        recordSent(singleDevice.id, [hue: hueLevel, saturation: saturationLevel, brightness: brightnessLevel], appType, appId)
        singleDevice.setColor([hue: convertHueValueToDefault(hueLevel), saturation: saturationLevel, level: brightnessLevel])
        if(levels.hue) sent.hue = levels.hue
        if(levels.saturation) sent.saturation = levels.saturation
        if(levels.brightness) sent.brightness = levels.brightness
    }
    if(setBrightness && !setColor){
        recordSent(singleDevice.id, [brightness: levels.brightness], appType, appId)
        if(checkIsFan(singleDevice)) singleDevice.setSpeed(levels.brightness)     // Need to convert from number to speed
        if(!checkIsFan(singleDevice)) singleDevice.setLevel(levels.brightness)
        sent.brightness = levels.brightness
    }
    if(setColorTemperature && !setColor){
        recordSent(singleDevice.id, [colorTemperature: levels.colorTemperature], appType, appId)
        singleDevice.setColorTemperature(levels.colorTemperature)
        sent.colorTemperature = levels.colorTemperature
    }
    if(sent) putLog(new Exception(), 'debug', 'Set [' + singleDevice + '] ' + sent, appLabel)
}

// Schedule tables hold [currentLevel:, appId:]; other maps hold the value itself
def getPlainLevels(levels){
    def plain = [:]
    if(!(levels instanceof Map)) return plain
    levels.each{type, value->
        if(!value) return
        def level = value
        if(value instanceof Map) level = value.currentLevel
        if(level) plain[type] = level
    }
    return plain
}

// Values in top take precedence. Color and color temperature exclude each other.
def combineLevels(base, top){
    def result = [:] + base
    if(top.hue || top.saturation) result.remove('colorTemperature')
    else if(top.colorTemperature){
        result.remove('hue')
        result.remove('saturation')
    }
    return result + top
}

def getTableLevels(singleDeviceId){
    def schedule = [:]
    def override = [:]
    getDeviceEvents(singleDeviceId).each{type, entry->
        if(entry?.schedule) schedule[type] = entry.schedule
        if(entry?.override) override[type] = entry.override
    }
    return combineLevels(getPlainLevels(schedule), override)
}

// For incremental schedules: drop any attribute that has been changed outside of the schedule
def removeOverriddenLevels(singleDeviceId, levels, appLabel = app.label){
    def overrides = getDeviceValues(singleDeviceId, 'override')
    if(!overrides) return levels
    def colorOverridden = overrides.hue || overrides.saturation
    return levels.findAll{type, value->
        if(overrides[type]) return false
        if(type == 'colorTemperature' && colorOverridden) return false
        if((type in ['hue', 'saturation']) && overrides.colorTemperature) return false
        return true
   }
}

// Apply a running schedule's levels to a device that was turned on outside of the apps
def applyScheduleLevels(singleDevice, appId, appLabel = app.label){
    def scheduled = getDeviceValues(singleDevice.id, 'schedule')
    if(!scheduled) return
    def levels = getPlainLevels(scheduled.findAll{type, value-> value?.appId == appId})
    levels = removeOverriddenLevels(singleDevice.id, levels, appLabel)
    if(!levels) return
    setDevicesMulti([[device: singleDevice, state: '', levels: levels]], 'time', appId, false, appLabel)
}

// state:      [value:, appType:, appId:, sent:, changed:]
// each level: [value:, appType:, appId:, sent:, override:, schedule: [currentLevel:, appId:]]
// sent = when an app last sent the value; changed = when the switch last turned on or off
// override = level set outside of a schedule; schedule = level a running schedule wants
def getDeviceEvents(singleDeviceId){
    def events = atomicState."allEvents${singleDeviceId}"
    if(!events) events = [:]
    return events
}

// childAppDevices can be expanded to include appId, to add cross-app info tips and warnings/errors in UI
def saveDeviceEvents(singleDeviceId, events){
    atomicState."allEvents${singleDeviceId}" = events.findAll{ it.value }
    def childAppDevices = getChildAppDevices()
    if(!childAppDevices.containsKey(singleDeviceId)) {
        childAppDevices[singleDeviceId] = []
        atomicState.childAppDevices = childAppDevices
    }
}

// childAppDevices = device ID -> IDs of the apps that have it as an output device
def getChildAppDevices(){
    def childAppDevices = [:]
    def stored = atomicState.childAppDevices
    if(stored instanceof Map) childAppDevices.putAll(stored)
    if(stored instanceof List) stored.each{ childAppDevices[it] = [] }     // Earlier versions stored only device IDs
    return childAppDevices
}

// Called when a child app is updated or uninstalled
def updateChildAppDevices(outputDevices, appId){
    def appKey = appId.toString()
    def deviceIds = []
    outputDevices.each{singleDevice-> deviceIds << singleDevice.id.toString() }

    def childAppDevices = getChildAppDevices()
    deviceIds.each{deviceId->
        if(!childAppDevices.containsKey(deviceId)) childAppDevices[deviceId] = []
    }

    def unused = []
    childAppDevices.keySet().each{deviceId->
        def appIds = childAppDevices[deviceId].findAll{ it != appKey }
        if(deviceIds.contains(deviceId)) appIds << appKey
        childAppDevices[deviceId] = appIds
        // Keep a device that a schedule is still controlling, even if its app hasn't registered yet
        if(!appIds && !getDeviceValues(deviceId, 'schedule')) unused << deviceId
    }
    unused.each{deviceId->
        childAppDevices.remove(deviceId)
        atomicState.remove("allEvents${deviceId}".toString())
    }
    atomicState.childAppDevices = childAppDevices
}

// Called in UI for notifying of same output device in other apps
def getOutputDeviceOtherChildAppNames(outputDevices, appType, appId){
    def appKey = appId.toString()
    def schedules = childApps.findAll{ it.id.toString() != appKey }
    def childAppDevices = getChildAppDevices()
    def scheduleNames = [:]
    outputDevices.each{singleDevice->
        def deviceId = singleDevice.id.toString()
        def matches = schedules.findAll{ childAppDevices[deviceId]?.contains(it.id.toString()) }.collect{ [appId: it.id, name: it.label.replace(appType.capitalize() + ' - ','')] }
        if(matches) scheduleNames[deviceId] = matches
    }
    return scheduleNames
}

// Returns attribute -> the field's value, for 'override' or 'schedule'
def getDeviceValues(singleDeviceId, field){
    def values = [:]
    getDeviceEvents(singleDeviceId).each{type, entry->
        if(entry?."$field") values[type] = entry."$field"
    }
    return values
}

def removeField(events, type, field){
    if(events[type]) events[type].remove(field)
}

// Call before sending commands, so the resulting events aren't captured as manual changes
// Turning a device off resets its overrides. Schedule levels are kept, so ongoing schedules resume.
def recordSent(singleDeviceId, values, appType, appId, switched = false){
    def events = getDeviceEvents(singleDeviceId)
    values.each{type, value->
        if(!events[type]) events[type] = [:]
        events[type].putAll([value: value, appType: appType, appId: appId, sent: now()])
     }
    if(switched) events.state.changed = now()
    if(values.state == 'off') events.each{type, entry-> entry.remove('override') }
    saveDeviceEvents(singleDeviceId, events)
}

// True if the device was turned off by something other than a schedule since the time given, and is still off
def checkTurnedOffExternally(singleDevice, since){
    def entry = getDeviceEvents(singleDevice.id).state
    if(!entry?.changed || !since) return false
    if(singleDevice.currentValue('switch') == 'on') return false
    return entry.value == 'off' && entry.appType != 'schedule' && entry.changed >= since
}

def getCurrentLevelFromTable(singleDeviceId, type, appLabel = app.label){
    def entry = getDeviceEvents(singleDeviceId)."$type"
    if(entry?.override) return entry.override
    if(entry?.schedule?.currentLevel) return entry.schedule.currentLevel
}

def getDeviceLastChangedAppType(singleDeviceId, currentState, appLabel = app.label){
    if(currentState != 'on' && currentState != 'off') return
    def entry = getDeviceEvents(singleDeviceId).state
    if(entry?.value == currentState) return entry.appType
}

// // True if the event is the result of a command an app just sent
def checkPriorEvent(singleDeviceId, levelType, eventValue, appId, appLabel = app.label){
    def entry = getDeviceEvents(singleDeviceId)."$levelType"
    if(!entry?.sent) return false
    if(now() - entry.sent > CONSTExpectedEventMilli()) return false
    def valueIsNumeric = false
    if(eventValue instanceof Number) valueIsNumeric = true
    if(eventValue instanceof CharSequence && eventValue.toString().isNumber()) valueIsNumeric = true
    if(!valueIsNumeric) return eventValue?.toString() == entry.value?.toString()
    return !checkLevelDifferent(eventValue, entry.value, levelType, appLabel)
}

def resumeDeviceScheduleMulti(multiDevice, appType, appLabel = app.label){
    if(!multiDevice) return
    multiDevice.each{singleDevice->
        clearNonScheduleDeviceSetting(singleDevice.id, appLabel)
     }
    def changes = multiDevice.collect{singleDevice->
        def levels = getPlainLevels(getDeviceValues(singleDevice.id, 'schedule'))
        def stateValue = 'off'
        if(levels) stateValue = ''
        [device: singleDevice, state: stateValue, levels: levels, isResume: true]
    }
    setDevicesMulti(changes, appType, null, false, appLabel)
}

def clearNonScheduleDeviceSetting(singleDeviceId, appLabel = app.label){
    if(!singleDeviceId) return
    def events = getDeviceEvents(singleDeviceId)
    if(!events.any{type, entry-> entry.override }) return
    events.each{type, entry-> entry.remove('override') }
    saveDeviceEvents(singleDeviceId, events)
}

def getStateMapSingle(singleDevice, action, appLabel = app.label){
    if(!action) return
    if(!singleDevice) return
    if(action != 'on' && action != 'off' && action != 'toggle') return
    
    if(action == 'toggle'){
        action = 'on'
        if(singleDevice.currentValue('switch') == 'on') action = 'off'
     }
     return action    // appLabel used by sensor
}

def updateTableCapturedState(singleDevice, action, appType = 'manual', appId, appLabel = app.label){
    if(action != 'on' && action != 'off') return
    def events = getDeviceEvents(singleDevice.id)
    if(action == 'off' && !events) return		// If off and was off, doesn't matter if 'manual' or not
    if(events.state?.value == action && events.state?.appType == 'manual') return 	// Several child apps can capture the same event, so only write if something is new
    // Off resets overrides; levels reported while turning on are not overrides
    events.each{type, entry-> entry.remove('override') }
    events.state = [value: action, appType: 'manual', changed: now()]
    saveDeviceEvents(singleDevice.id, events)
    putLog(new Exception(), 'trace', '[' + singleDevice + '] captured state ' + action, appLabel)
}

//Not used by Pico or Cube
def mergeMapToTableMulti(multiDevice, oldTableName, newMap, appLabel = app.label){
    if(!multiDevice) return
    if(!newMap) return
    multiDevice.each{singleDevice ->
        mergeMapToTableSingle(singleDevice, oldTableName, newMap, appLabel)
    }
}

// tableName = 'nonSchedule' (overrides), 'schedule' or 'incremental'
def mergeMapToTableSingle(singleDevice, tableName, newMap, appLabel = app.label){
    if(!singleDevice) return
    if(!newMap) return
    
    if(tableName != 'nonSchedule' && tableName != 'schedule' && tableName != 'incremental') {
        putLog(new Exception(), 'error', 'Invalid table name ' + tableName + ' sent to mergeMapToTableSingle (ignore if new install)', appLabel)

        return
    }
    def field = 'schedule'
    if(tableName == 'nonSchedule') field = 'override'

    def events = getDeviceEvents(singleDevice.id)
    // Color and color temperature replace each other
    if(newMap.hue || newMap.saturation) removeField(events, 'colorTemperature', field)
    if(!newMap.hue && !newMap.saturation && newMap.colorTemperature){
        removeField(events, 'hue', field)
        removeField(events, 'saturation', field)

    }
    newMap.each{newKey, newValue->
        if(newValue == null) {
            putLog(new Exception(), 'warn', 'Null ' + newKey + ' sent to ' + tableName + ' for ' + singleDevice, appLabel)
            return
        }
        if(newKey == 'brightness' && !checkIsDimmable(singleDevice)) return
        if(newKey in ['hue', 'saturation'] && !checkIsColor(singleDevice)) return
        if(newKey == 'colorTemperature' && !checkIsColorTemperature(singleDevice)) return
        if(!events[newKey]) events[newKey] = [:]
        events[newKey][field] = newValue
        if(tableName == 'schedule') removeField(events, newKey, 'override')    //On schedule start, clear overrides

    }
    saveDeviceEvents(singleDevice.id, events)
}

def clearTableByDeviceAndAppId(singleDeviceId, tableName, appId, appLabel = app.label){
    if(!singleDeviceId) return
    def events = getDeviceEvents(singleDeviceId)
    def found = false
    events.each{type, entry->
        if(entry.schedule && entry.schedule.appId == appId) {
            entry.remove('schedule')
            found = true
        }
    }
    if(!found) return
    saveDeviceEvents(singleDeviceId, events)
    return true
}

def clearTableByDeviceAndType(singleDeviceId, tableName, type, appLabel = app.label){
    if(!singleDeviceId) return
    def field = 'schedule'
    if(tableName == 'nonSchedule') field = 'override'
    def events = getDeviceEvents(singleDeviceId)
    if(!events[type]?.containsKey(field)) return
    removeField(events, type, field)
    saveDeviceEvents(singleDeviceId, events)
    return true
}

// Remove a schedule's levels from every device
def clearTableByAppId(tableName, appId, appLabel = app.label){
    atomicState.childAppDevices?.each{singleDeviceId->
        clearTableByDeviceAndAppId(singleDeviceId, tableName, appId, appLabel)
    }
    return true
}

def updateTableCapturedLevel(singleDevice, levelType, newLevel, appLabel = app.label){
    if(newLevel == null) return
    // An off device cannot be overridden
    if(singleDevice.hasCapability('Switch') && singleDevice.currentValue('switch') != 'on') return
    // Ignore levels a device reports as it turns on
    def switched = getDeviceEvents(singleDevice.id).state
    if(switched?.value == 'on' && switched.changed && now() - switched.changed < CONSTExpectedEventMilli()) return
    def tableLevel = getCurrentLevelFromTable(singleDevice.id, levelType, appLabel)

    if(!tableLevel){      // Exclude defaults (or maybe capture them as nonSchedule? Or have a separate table for them?)
        if(levelType == 'brightness') tableLevel = CONSTDeviceDefaultBrightness()
        if(levelType == 'colorTemperature') tableLevel = CONSTDeviceDefaultColorTemperature()
        if(levelType == 'saturation') tableLevel = 100
    }
    
    if(!checkLevelDifferent(tableLevel,newLevel,levelType,appLabel)) return
    putLog(new Exception(), 'trace', '[Device Id: ' + singleDevice.id + '] captured ' + levelType + ' to ' + newLevel + ' (current/table/default was ' + tableLevel + ')', appLabel)
    
    if(newLevel == 0) newLevel++
    def levelMap = [(levelType):newLevel]
    mergeMapToTableSingle(singleDevice, 'nonSchedule', levelMap, appLabel)
}

def getAppTypeFromChild(childApp, appType){
    try {
        return childApp.getAppType() == appType
    } catch(Exception e) {
        return false
    }
}

def getCubeSide(singleDeviceId, eventId, eventValue, appLabel = app.label){
    if(!eventValue.isNumber()) return
    def all = [:]
    if(atomicState?.cube) all = atomicState.cube
    def entry = [:]
    if(all?."$singleDeviceId") entry = all."$singleDeviceId"

    if(entry?.eventId && entry?.eventId != eventId){
        entry = [eventId: eventId, prior: entry.current, current: convertToInteger(eventValue)]
        all."$singleDeviceId" = entry
        atomicState.cube = all
    }
    if(!entry?.eventId) {
        entry = [eventId: eventId, prior: 0, current: convertToInteger(eventValue)]
        all."$singleDeviceId" = entry
        atomicState.cube = all
    }
    return convertToInteger(entry.prior)
}

def changeMode(mode, appLabel = app.label){
    if(location.mode == mode) return
    def message = 'Changed Mode from ' + location.mode + ' to ' + mode + '.'
    pauseActions()
    setLocationMode(mode)
    putLog(new Exception(), 'debug', message, appLabel)
}

// Send SMS text message to $phone with $message
//SMS IS NO LONGER SUPPORTED
// Needs to be rewritten fro whatever supported method(s)
/*
def sendPushNotification(phone, message, appLabel = app.label){
    def now = new Date().getTime()
    def seconds = (now - atomicState.contactLastNotification) / 1000
    if(seconds < 361) {
        putLog(new Exception(), 'info', 'Did not send push notice for ' + evt.displayName + ' ' + evt.value + 'due to notification sent ' + seconds + ' ago.', appLabel)
        return
    }
    pauseActions()
    atomicState.contactLastNotification = now
    speechDevice.find{it ->
        if(it.id == deviceId) {
            if(it.deviceNotification(message)) putLog(new Exception(), 'debug', 'Sent phone message to ' + phone + ' "' + message + '"', appLabel)
        }
    }
}

def sendVoiceNotification(deviceId, message, appLabel = app.label){
    if(!deviceId)  return
    pauseActions()
    speechDevice.find{it ->
        if(it.id == deviceId) {
            if(it.speak(message)) putLog(new Exception(), 'debug', 'Played voice message on ' + deviceId + ' "' + message + '"', appLabel)
        }
    }
}
*/

def getCurrentLevelFromTableOrDefault(singleDevice, type, appLabel = app.label){
    def levelValue = getCurrentLevelFromTable(singleDevice.id, type, appLabel)
    if(type == 'brightness' && checkIsFan(singleDevice, appLabel)) return levelValue       // Fans do not use default levels
    if(!levelValue) levelValue = getDeviceLevelDefault(type, appLabel)
    if(type == 'hue') return levelValue
    if(type == 'saturation'){
        if(!levelValue){
            if(getCurrentLevelFromTable(singleDevice.id, 'hue', appLabel)){
                levelValue = 100
            }
        }
    }
    return levelValue
}

// Call when writting to the device
def convertHueValueToDefault(hueValue, appLabel = app.label){
    if(hueValue == null) return
    def returnValue = hueValue
    if(!settings['hiRezHue']) returnValue = Math.round(hueValue / 3.6) as Integer
    return returnValue
}

// Call when reading from the device
def convertHueValueFromDefault(hueValue, appLabel = app.label){
    if(hueValue == null) return
    def returnValue = hueValue
    if(!settings['hiRezHue']) returnValue = Math.round(hueValue * 3.6) as Integer

    if(returnValue <  1) returnValue = 1
    if(returnValue > 360) returnValue = 360
    return returnValue
}

def getDeviceLevelDefault(type, appLabel = app.label){
    if(type == 'brightness') return CONSTDeviceDefaultBrightness()
    if(type == 'colorTemperature') return CONSTDeviceDefaultColorTemperature()
    if(type == 'hue') return
    if(type == 'saturation') return
}

def getCurrentLevelFromDevice(singleDevice, levelType, appLabel = app.label){
    if(levelType == 'switch') return singleDevice.currentValue('switch')
    if(levelType == 'brightness' && checkIsFan(singleDevice, appLabel)) return singleDevice.currentValue('speed')
    if(levelType == 'brightness') return singleDevice.currentValue('level')
    if(levelType == 'colorTemperature') return singleDevice.currentValue('colorTemperature')
    if(levelType == 'hue') return convertHueValueFromDefault(singleDevice.currentValue('hue'), appLabel)
    if(levelType == 'saturation') return singleDevice.currentValue('saturation')
}

// Current device value, in the same scale as the tables
def getDeviceRawValue(singleDevice, levelType, appLabel = app.label){
    if(levelType == 'switch') return singleDevice.currentValue('switch')
    if(levelType == 'brightness' && checkIsFan(singleDevice, appLabel)) return singleDevice.currentValue('speed')
    if(levelType == 'brightness') return singleDevice.currentValue('level')
    if(levelType == 'colorTemperature') return singleDevice.currentValue('colorTemperature')
    if(levelType == 'hue') return convertHueValueFromDefault(singleDevice.currentValue('hue'), appLabel)
    if(levelType == 'saturation') return singleDevice.currentValue('saturation')
}

def getLevelTolerance(levelType, appLabel = app.label){
    if(levelType == 'brightness') return CONSTBrightnessTolerance()
    if(levelType == 'hue') return CONSTHueTolerance()
    if(levelType == 'saturation') return CONSTSaturationTolerance()
    if(levelType == 'colorTemperature') return CONSTColorTemperatureTolerance()
}

// If newLevel is different from oldLevel, return true
// If newLevel is null, return false
// Hue needs to be pre-converted, if from device
def checkLevelDifferent(firstLevel, secondLevel, levelType, appLabel = app.label){
    tolerance = getLevelTolerance(levelType)
	valueDistance = getValueDistance(firstLevel, secondLevel, levelType)
    if(valueDistance == null) return true
    if(valueDistance > tolerance) return true
    return false
}

def getValueDistance(firstLevel, secondLevel, levelType){
    if(firstLevel == null) return null
    if(secondLevel == null) return null
    if(!firstLevel.toString().isNumber() || !secondLevel.toString().isNumber()){      // e.g. fan speeds ('low', 'medium', 'high')
        if(firstLevel.toString() == secondLevel.toString()) return 0
        return null
    }
    def difference = Math.abs(firstLevel.toBigDecimal().intValue() - secondLevel.toBigDecimal().intValue())
    if(levelType == 'hue') difference = Math.min(difference, 360 - difference)
    return difference
}


def combineMaps(map1, map2, map3 = '', map4 = '', map5 = '', appLabel = app.label){
    def returnMap = [:]
    if(map1) returnMap += map1
    if(map2) returnMap += map2
    if(map3) returnMap += map3
    if(map4) returnMap += map4
    if(map5) returnMap += map5
    return returnMap
}


def _getNextLevelDimmable(singleDevice, action, numberOfSteps, pushType = 'push', appLabel = app.label){
    if(action != 'dim' && action != 'brighten') return
    if(checkIsFan(singleDevice, appLabel)) return _getNextLevelFan(singleDevice, action, appLabel)
    if(!checkIsDimmable(singleDevice, appLabel)) return

    if(pushType != 'push' && pushType != 'hold') pushType = 'push' 
    if(!numberOfSteps){
        if(pushType == 'push') numberOfSteps = CONSTPushDimmingTotalSteps()
        if(pushType == 'hold') numberOfSteps = CONSTHoldDimmingTotalSteps()
    }

    def multiplier = getOptimalGeometricProgressionFactor(numberOfSteps, pushType, appLabel)
    reverse = false
    if(action == 'dim') reverse = true
    def levelsList = computeGeometricProgression(multiplier, numberOfSteps, reverse, appLabel)
    def oldLevel = getCurrentLevelFromTable(singleDevice.id, 'brightness', appLabel)

    if(!oldLevel && checkIsOn(singleDevice, appLabel)) oldLevel = getCurrentLevelFromDevice(singleDevice, 'brightness', appLabel)
    if(!oldLevel){
        if(action == 'brighten') return 1
        if(action == 'dim') return 100
    }
    if (action == 'dim'){
        newLevel = levelsList.find {it < oldLevel}
        if(!newLevel) return 1
        return newLevel
    }
    newLevel = levelsList.find {it > oldLevel}
    if(!newLevel) return 100
    return newLevel
}

def _getNextLevelFan(singleDevice, action, appLabel = app.label){
    if(!checkIsFan(singleDevice, appLabel)) return
    if(action != 'dim' && action != 'brighten') return
    def oldLevel = getCurrentLevelFromTable(singleDevice.id, 'brightness', appLabel)
    if(!oldLevel && checkIsOn(singleDevice, appLabel)) oldLevel = getCurrentLevelFromDevice(singleDevice, 'brightness', appLabel)

    if(action == 'brighten'){
        if(oldLevel == 'off') return 'low'
        if(oldLevel == 'high') return 'off'
        if(oldLevel == 'low' || oldLevel == 'medium-low') return 'medium'
        if(oldLevel == 'medium' || oldLevel == 'medium-high') return 'high'
        if(!oldLevel || oldLevel == 'off') return 'low'
    }
    if(!oldLevel) return
    if(oldLevel == 'off') return 'high'
    if(oldLevel == 'low') return 'off'
    if(oldLevel == 'high') return 'medium'
    if(oldLevel == 'medium-high') return 'medium'
    if(oldLevel == 'medium') return 'low'
    if(oldLevel == 'medium-low') return 'low'
}

// Gets multiplier factor used in getOptimalGeometricProgressionFactor
// Not used
// [chatGPT]
/*
def computeOptimalGeometricProgressionFactor(numberOfSteps, appLabel = app.label) {
    if(numberOfSteps == null) return null

    numberOfSteps = numberOfSteps as Integer

    if(numberOfSteps < 2 || numberOfSteps > 30) return null

    // Search using six decimal places
    for(int factor = 1000001; factor <= 10000000; factor++) {
        double multiplier = factor / 1000000.0

        def values = computeGeometricProgression(multiplier, false, appLabel)

        if(values != null && values.size() == numberOfSteps) {
            return multiplier
        }
    }

    return null
}
*/
// Calculates list of values in a geometric progression from 1 to 100 (or reverse if specified) using the given multiplier and number of steps.
// Returns list
// Used by an fairly unneccesary info tip
def computeGeometricProgression(multiplier, numberOfSteps, reverse = false, appLabel = app.label) {
    if(multiplier == null || multiplier <= 1) return null
    if(numberOfSteps == null) return null
    numberOfSteps = numberOfSteps as Integer
    if(numberOfSteps < 2 || numberOfSteps > 100) return null
    def values = []
    if(reverse){
        double value = 100.0
        int previousValue = 101
        for(int i = 0; i < numberOfSteps - 1; i++) {
            int remainingSteps = numberOfSteps - 1 - i
            int roundedValue = Math.round(value) as Integer
            // Enforce minimum decrement of 1
            int maximumValue = previousValue - 1
            // Reserve enough room to reach 1
            int minimumValue = 1 + remainingSteps
            roundedValue = Math.max(
                minimumValue,
                Math.min(maximumValue, roundedValue)
            )
            values << roundedValue
            previousValue = roundedValue
            value /= multiplier
        }
        values << 1
    }
    if(!reverse){
        double value = 1.0
        int previousValue = 0
        for(int i = 0; i < numberOfSteps - 1; i++) {
            int remainingSteps = numberOfSteps - 1 - i
            int roundedValue = Math.round(value) as Integer
            // Enforce minimum increment of 1
            int minimumValue = previousValue + 1
            // Reserve enough room to reach 100
            int maximumValue = 100 - remainingSteps
            roundedValue = Math.min(
                maximumValue,
                Math.max(minimumValue, roundedValue)
            )
            values << roundedValue
            previousValue = roundedValue
            value *= multiplier
        }
        values << 100
    }
    return values
}

def getOptimalGeometricProgressionFactor(numberOfSteps, pushType = 'push', appLabel = app.label){
    if(numberOfSteps == null && pushType == 'push') numberOfSteps = CONSTPushDimmingTotalSteps()
    if(numberOfSteps == null && pushType == 'hold') numberOfSteps = CONSTHoldDimmingTotalSteps()

    numberOfSteps = numberOfSteps as Integer
    if(numberOfSteps < 2) numberOfSteps = 2

    def factors = getProgressionFactorsList()

    int index = Math.min(numberOfSteps - 2, factors.size() - 1)
    return factors[index]
}

def getProgressionFactorsList(){
        return [100.0, 10.0, 4.6416, 3.1623, 2.5119, 2.1545, 1.9307, 1.7783, 1.6682, 1.5849,
        1.52, 1.4678, 1.4252, 1.3895, 1.3594, 1.3336, 1.3112, 1.2916, 1.2743, 1.259,
        1.2452, 1.2329, 1.2217, 1.2116, 1.2023, 1.1938, 1.186, 1.1788, 1.1722, 1.166,
        1.1602, 1.1548, 1.1498, 1.1451, 1.1407, 1.1365, 1.1326, 1.1289, 1.1254, 1.1221,
        1.1189, 1.1159, 1.1131, 1.1104, 1.1078, 1.1053, 1.103, 1.1007, 1.0986, 1.0965,
        1.0945]
}

// computes the number of steps to get from 1 to 100 by x * 1.y
// Returns null if factor is outside 1..2
// [chatGPT]
def computeGeometricProgressionSteps(factor, appLabel = app.label){
    if(!factor) return

    double dFactor = factor as double
    if(dFactor < 1.0) return
    if(dFactor > 100) return

    long priorStep = 1
    int count = 0

    while(priorStep < 100){
        long thisStep = Math.round(dFactor * priorStep)

        if(thisStep <= priorStep) thisStep = priorStep + 1

        priorStep = thisStep
        count++
    }

    return count
}

def convertToInteger(value, appLabel = app.label){
    if(value == null) return null
    if(value instanceof Integer) return value
    if(value instanceof String && value.isInteger()) return value.toInteger()
    if(value instanceof String && value.isNumber()) return new BigDecimal(value).intValue()
    int returnValue = value
    return returnValue
}

// pauseActions is called BEFORE a device change is made
// Clock counts from the previous change
// Can't be per device, because of Hue (etc) devices, many simultaneous commands could still overload it or put them out of order
def pauseActions(appLabel = app.label){
    lastAction = atomicState.'lastActionTime'
    if(!lastAction) lastAction = 0
    if((lastAction + CONSTDeviceActionDelayMillis()) < now()) {
        atomicState.'lastActionTime' = now()
        return        // No delay required
    }

    delayTime = CONSTDeviceActionDelayMillis() - (now() - lastAction)
    putLog(new Exception(), 'debug', 'Pausing execution: ' + delayTime + 'ms', appLabel)
    
    pauseExecution(delayTime)
    atomicState.'lastActionTime' = now()
}

// ***************************************************************************** 
// *                                                                           *
// *                                                                           *
// * Date functions                                                            *
// *                                                                           *
// *                                                                           *
// *****************************************************************************

def getCalendar(year, month, day, timeZone) {
    if(month < 1 || month > 12) return null

    def februaryDays = 28
    if(isLeapYear(year)) februaryDays = 29
    def daysInMonth = [
        31,
        februaryDays,
        31, 30, 31, 30,
        31, 31, 30, 31, 30, 31
    ]

    if(day < 1 || day > daysInMonth[month - 1]) return null

    Calendar cal = Calendar.getInstance(timeZone)
    cal.clear()
    cal.setLenient(false)
    cal.set(year, month - 1, day)

    return cal
}

def getCurrentYear(timeZone) {
    Calendar cal = Calendar.getInstance(timeZone)
    cal.setTimeInMillis(now())
    return cal.get(Calendar.YEAR)
}

def isLeapYear(year) {
    return (year % 4 == 0 && year % 100 != 0) || year % 400 == 0
}

def getCalendarYearDay(year, day, timeZone) {
    def daysInYear = 365
    if(isLeapYear(year)) daysInYear = 366

    if(day < 1 || day > daysInYear) return null

    Calendar cal = Calendar.getInstance(timeZone)
    cal.clear()
    cal.setLenient(false)
    cal.set(Calendar.YEAR, year)
    cal.set(Calendar.DAY_OF_YEAR, day)

    return cal
}

def getCalendarWeekday(Calendar cal, timeZone) {
    if(!cal) return null

    def format = new java.text.SimpleDateFormat('EEEE', Locale.ENGLISH)
    format.setTimeZone(timeZone)

    return format.format(cal.getTime())
}

def getCalendarDateString(Calendar cal, timeZone) {
    if(!cal) return null

    def format = new java.text.SimpleDateFormat('MM/dd/yyyy')
    format.setTimeZone(timeZone)

    return format.format(cal.getTime())
}

def getDateParts(dateString) {
    if(!dateString) return null

    def value = dateString.toString().trim().replace('\\', '/')

    // Julian date
    if(value ==~ /\d{1,3}/) return [julian: convertToInteger(value)]

    if(!(value ==~ /[\d\/.]+/)) {
        atomicState.dateErrors += 'Warning: Invalid date "' + dateString + '".<br>'
        return null
    }

    def parts = value.split('[/.]', -1)

    if((parts.size() != 2 && parts.size() != 3) || parts.any { !(it ==~ /\d{1,4}/) }) {
        atomicState.dateErrors += 'Warning: Invalid date "' + dateString + '".<br>'
        return null
    }

    def month
    def day

    month = convertToInteger(parts[0])
    day = convertToInteger(parts[1])
    if(value.contains('.')) {
        day = convertToInteger(parts[0])
        month = convertToInteger(parts[1])
    }

    def year = ''
    if(parts.size() > 2){
        if(parts[2].toString().length() == 3 || parts[2].toString().length() > 4) {
            atomicState.dateErrors += 'Warning: Invalid year with "' + dateString + '".<br>'
            return null
        }
    	year = convertToInteger(parts[2])
    	if(year.toString().length() == 1 || year.toString().length() == 2) year += 2000
    }

    return [month: month, day: day, year: year]
}

def setCalendarYear(Calendar source, year, timeZone) {
    if(!source) return null

    return getCalendar(
        year,
        source.get(Calendar.MONTH) + 1,
        source.get(Calendar.DAY_OF_MONTH),
        timeZone
    )
}

def processDates(includeDates, excludeDates, days, retrieveErrors = true, appLabel = app.label) {
    timeZone = location.timeZone
    currentYear = getCurrentYear(timeZone)

    def yearEnd = getCalendar(currentYear, 12, 31, timeZone)
    def daysInYear = yearEnd.get(Calendar.DAY_OF_YEAR)

    def includeList = []
    def excludeList = []

    atomicState.dateErrors = ''

    includeDates = cleanDateString(includeDates)
    excludeDates = cleanDateString(excludeDates)

    // No include dates means all days are initially included
    if(!includeDates) {
        includeList.addAll(getDaysInRange(getCalendar(currentYear, 1, 1, timeZone), getCalendar(currentYear, 12, 31, timeZone), currentYear))
    }

    // Process included dates
    if(includeDates) {
        def dateStringsList = includeDates.split(/[,;]/).findAll { it }

        dateStringsList.each { dateString ->
            if(dateString.contains('-')) {
                def rangeList = processDateStringRange(dateString, currentYear, timeZone, appLabel)
                if(rangeList) includeList.addAll(rangeList)
            }
            if(!dateString.contains('-')) {
                def cal = processDateStringIndividual(dateString, currentYear, timeZone, appLabel)

                if(cal && cal.get(Calendar.YEAR) == currentYear) {
                    includeList.add(cal.get(Calendar.DAY_OF_YEAR))
                }
            }
        }
    }

    // Process excluded dates
    if(excludeDates) {
        def dateStringsList = excludeDates.split(/[,;]/).findAll { it }

        dateStringsList.each { dateString ->
            if(dateString.contains('-')) {
                def rangeList = processDateStringRange( dateString, currentYear, timeZone, appLabel)
                if(rangeList) excludeList.addAll(rangeList)
            }
            if(!dateString.contains('-')) {
                def cal = processDateStringIndividual(dateString, currentYear, timeZone, appLabel)

                if(cal && cal.get(Calendar.YEAR) == currentYear) {
                    excludeList.add(cal.get(Calendar.DAY_OF_YEAR))
                }
            }
        }
    }

    // Days of the week
    includeList = includeList.findAll{
        checkDateInDayList(it, days, currentYear, timeZone)
    }
    includeList = includeList.findAll { !excludeList.contains(it) }
    finalList = includeList.unique().sort()
    

    if(!retrieveErrors) atomicState.remove('dateErrors')

    if(finalList.size() == daysInYear) return

    return finalList
}

def processDateStringIndividual(dateString, currentYear, timeZone, appLabel = app.label) {
    def parts = getDateParts(dateString)
    if(parts == null) return null

    if(parts.julian != null) {
        def cal = getCalendarYearDay(currentYear, parts.julian, timeZone)

        if(cal) return cal
        atomicState.dateErrors += 'Warning: Invalid Julian date "' + dateString + '".<br>'

        return
    }

    if(parts.year && parts.year != currentYear) return

    def cal = getCalendar(currentYear, parts.month, parts.day, timeZone)

    if(cal) return cal
    atomicState.dateErrors += 'Warning: Invalid date "' + dateString + '".<br>'
    return null
}

def processDateStringRange(dateString, currentYear, timeZone, appLabel = app.label) {
    def dates = dateString.split('-', -1)

    if(dates.size() != 2) {
        atomicState.dateErrors += 'Warning: Invalid date range "' + dateString + '".<br>'
        return null
    }

    def firstParts = getDateParts(dates[0])
    def secondParts = getDateParts(dates[1])
    
    if(firstParts == null) return null
    if(secondParts == null) return null
    def listOfDays = []
    def firstDate
    def secondDate

    if(firstParts.julian != null && secondParts.month) {
        atomicState.dateErrors += 'Warning: You can\'t mix regular dates and julian days within the same date range in "' + dateString +'".<br>'
        return null
    }
    if(secondParts.julian && firstParts.month) {
        atomicState.dateErrors += 'Warning: You can\'t mix regular dates and julian days within the same date range in "' + dateString +'".<br>'
        return null
    }
    if(firstParts.julian != null){
        if(firstParts.julian < 1 || firstParts.julian > 366){
            atomicState.dateErrors += 'Warning: Invalid date in range "' + dateString + '".<br>'
            return null
        }
    }
    if(secondParts.julian != null){
        if(secondParts.julian < 1 || secondParts.julian > 366){
            atomicState.dateErrors += 'Warning: Invalid date in range "' + dateString + '".<br>'
            return null
        }
    }

    if(firstParts.julian != null || secondParts.julian != null) {
        def yearEnd = getCalendar(currentYear, 12, 31, timeZone)
        def daysInYear = yearEnd.get(Calendar.DAY_OF_YEAR)
        if(firstParts.julian > secondParts.julian) {
            listOfDays.addAll(getDaysInJulianRange(firstParts.julian, daysInYear))
            listOfDays.addAll(getDaysInJulianRange(1, secondParts.julian))
        }
        if(firstParts.julian <= secondParts.julian) listOfDays.addAll(getDaysInJulianRange(firstParts.julian, secondParts.julian))
        return listOfDays
    }

    if(firstParts.year && !secondParts.year) {
        atomicState.dateErrors += 'Warning: Invalid date in range "' + dateString + '".<br>'
        return null
    }

    // Reverse date ranges
    if(firstParts.year && secondParts.year && firstParts.year > secondParts.year) {
        atomicState.dateErrors += 'Warning: Invalid date range "' + dateString + '".<br>'
        return null
    }
    if(firstParts.year && secondParts.year && firstParts.year == secondParts.year && firstParts.month > secondParts.month) {
        atomicState.dateErrors += 'Warning: Invalid date range "' + dateString + '".<br>'
        return null
    }
    if(firstParts.year && secondParts.year && firstParts.year == secondParts.year && firstParts.month == secondParts.month && firstParts.day > secondParts.day) {
        atomicState.dateErrors += 'Warning: Invalid date range "' + dateString + '".<br>'
        return null
    }

    // Future range
    if(firstParts.year && firstParts.year > currentYear) return null
    // Past range
    if(secondParts.year && secondParts.year < currentYear) {
        atomicState.dateErrors += 'Warning: The date range "' + dateString + '" is in the past.<br>'
        return null
    }
    // No years, cross 12/31, getDaysInRange for both parts of year 
    if(!firstParts.year && !secondParts.year && (firstParts.month > secondParts.month || (firstParts.month == secondParts.month && firstParts.day > secondParts.day))){
        // end of year, first-12/31
        firstDate = getCalendar(currentYear, firstParts.month, firstParts.day, timeZone)
        secondDate = getCalendar(currentYear, 12, 31, timeZone)
        listOfDays.addAll(getDaysInRange(firstDate, secondDate, currentYear) ?: [])
        if(listOfDays.isEmpty()) {
            atomicState.dateErrors += 'Warning: Invalid date range "' + dateString + '".<br>'
            return null
        }

        // start of year, 1/1-second
        firstDate = getCalendar(currentYear, 1, 1, timeZone)
        secondDate = getCalendar(currentYear, secondParts.month, secondParts.day, timeZone)
        listOfDays.addAll(getDaysInRange(firstDate, secondDate, currentYear) ?: [])
        if(listOfDays.isEmpty()) {
            atomicState.dateErrors += 'Warning: Invalid date range "' + dateString + '".<br>'
            return null
        }

        return listOfDays
    }
    // Use Jan 1 for prior year start
    if(firstParts.year && firstParts.year < currentYear) {
        firstParts.day = 1
        firstParts.month = 1
    }
    // Use Dec 31 for future year end
    if(secondParts.year && secondParts.year > currentYear) {
        secondParts.day = 31
        secondParts.month = 12
    }

    // Construct and validate dates using their assigned years
    firstDate = getCalendar(currentYear, firstParts.month, firstParts.day, timeZone)
    secondDate = getCalendar(currentYear, secondParts.month, secondParts.day, timeZone)

    if(!firstDate || !secondDate) {
        atomicState.dateErrors += 'Warning: Invalid date in range "' + dateString + '".<br>'
        return null
    }

    return getDaysInRange(firstDate, secondDate, currentYear)
}

def getDaysInRange(Calendar firstDate, Calendar secondDate, currentYear) {
    if(!firstDate) return null
    if(!secondDate) return null
    def cal = firstDate.clone() as Calendar
    def listOfDays = []

    while(!cal.after(secondDate)) {
        if(cal.get(Calendar.YEAR) == currentYear) {
            listOfDays << cal.get(Calendar.DAY_OF_YEAR)
        }
        cal.add(Calendar.DAY_OF_YEAR, 1)
    }

    return listOfDays
}

def getDaysInJulianRange(firstDate, secondDate) {
    def listOfDays = []
    for(int i = firstDate; i <= secondDate; i++){
        listOfDays.add(i)
    }
    return listOfDays
}

def checkDateInDayList(dateValue, days, currentYear, timeZone) {
    if(dateValue == null) return false
    if(!days) return true

    def cal = getCalendarYearDay(currentYear, dateValue, timeZone)
    if(!cal) return false

    def weekday = getCalendarWeekday(cal, timeZone)

    return days.contains(weekday)
}

def checkNowInDayList(days, timeZone = location.timeZone) {
    if(!days) return true

    def cal = Calendar.getInstance(timeZone)
    cal.setTimeInMillis(now())

    return days.contains(getCalendarWeekday(cal, timeZone))
}

def cleanDateString(dateString) {
    if(!dateString) return null

    return dateString.toString()
        .replaceAll('\\\\', '/')
        .replaceAll('\\s', '')
}

def getDateProcessingErrors(appLabel = app.label) {
    def returnValue = atomicState.dateErrors
    atomicState.remove('dateErrors')
    return returnValue
}

// Returns true if now is between two times
// Returns true for null values
def checkNowBetweenTimes(startTime, stopTime, appLabel = app.label){
    if(startTime == null) return true
    if(stopTime == null) return true
    if(startTime == stopTime) return true
    currentTime = getTimeOfDayInMillis(now(), appLabel)

    if(startTime < stopTime) {
        if(currentTime >= startTime && currentTime < stopTime) return true
        return false
    }

    if(currentTime >= startTime) return true
    if(currentTime < stopTime) return true
    return false
}

def getPrintDateTimeFormat(datetime, appLabel = app.label){
    return new Date(datetime).format('h:mma MMM dd, yyyy', location.timeZone)
}

def getSunriseSunset(type, appLabel = app.label){
    if(!type) return
    if(type == 'sunrise') return getSunrise('', appLabel)
    if(type == 'sunset') return getSunset('', appLabel)
}

// Returns date/time of sunrise in format of yyyy-MM-dd'T'HH:mm:ss.SSSZZZZ
// negative is true of false
def getSunrise(offset = false, appLabel = app.label){
    if(offset) return getSunriseAndSunset().sunrise.getTime() + (offset * CONSTMinuteInMilli())
    if(!offset) return getSunriseAndSunset().sunrise.getTime()
}

// Returns date/time of sunset in format of yyyy-MM-dd'T'HH:mm:ss.SSSZZZZ
def getSunset(offset = false, appLabel = app.label){
    if(offset) return getSunriseAndSunset().sunset.getTime() + (offset * CONSTMinuteInMilli())
    if(!offset) return getSunriseAndSunset().sunset.getTime()
}

def checkToday(time, appLabel = app.label){
    if(time + CONSTDayInMilli() > now()) return true
}

def displayScheduleTip(){
    if(hideTips) return
    section(){
        scheduleText = 'Schedules allow performing actions on switches and lights (e.g. turn on, off, dim, set color, etc.) at specific times, \
and will run daily. Devices can be set to progressively change by setting both start and stop values for brightness or color. If a \
device is turned off, the schedule continues to run, so <i>when it is</i> turned on, it will do so at the correct level(s). You \
can also select specific weekdays and dates, and other factors like Mode. Schedules also support sunrise and sunset. Use cases:<br>\
        • Set a porch light to turn on at sunset and off at sunrise<br>\
        • Set room lights to turn on and get dimmer as it gets later in the evening<br>\
        • Set room lights to be dimmer as it gets later in the evening, when and if they are turned on<br>\
        • Set lights to turn off at night<br>\
        • Set a bedroom light to turn on in the morning, on weekdays (and progressively brighten for a couple minutes)<br>\
        • Set irrigation (or pool) controls for different times based on the season (by setting a schedule for each season, limited to those dates)<br>\
        • Turn off all devices when everyone leaves, within a certain time (or any time, by setting start time the same as stop time)<br>\
        • Turn on certain devices when someone arrives, within a certain time (or any time, by setting start time the same as stop time)<br>\
        • Set a color of a light based on who is home, based on the time (e.g. if a child is not home an hour after sunset, set a light to red)<br>\
        • Send a notification based on who is home (e.g. a child arriving/departing, during a certain time, or in general).'
        displayInfo(scheduleText)
    }
}

def displayPicoTip(){
    if(hideTips) return
    section(){
        picoText = 'The Pico app is designed for Lutron Caseta switches and Pico remotes. It may or may not work for other 2, 4 or 5 button devices. \
Actions include on, off, toggle, dim, brighten, and "resume schedule" (more on that below). It supports push, and hold (no double tap yet). \
It allows quickly setting up remotes to work (select a Pico, set a device, and save), or more advanced options of defining specific actions for each button, \
and/or defining different devices per button. It allows scheduling, such that a remote can do different things at different times, as well as presence. \
The "resume" option resets back to a schedule. For instance, if the brightness set by a schedule is overridden, selecting resume has the schedule take \
back over. Use cases:<br>\
        • Control a light or group of lights<br>\
        • Control any (smart) switched device (i. e. blinds, irrigation, fans, etc.)<br>\
        • With 5-button Picos, set center button to toggle the ceiling fan (and other buttons control the lights)<br>\
        • Using a 2 button Pico, control two bedside lamps by setting both as "toggle"<br>\
        • When turning on a bedroom lamp, turn off the living room (or porch) light<br>\
        • Set push to control one light, but hold to control lights in an adjacent room<br>\
        • Set push to dim, but hold to progressively dim<br>\
        • Set light switch to send a notification during the day as a honeypot for would be intruders (notifications aren\'t yet a feature, but soon)<br>\
        • Set switches for a pool pump or irrigation for pool cleaner/landscaper for their time and day, but repurpose the switch for outdoor lighting at other times<br>\
        • Schedule a porch light to be dim, but set the "on" button to set it to full brightness, and "off" button has it go back to dim per the schedule.'
        displayInfo(picoText)
    }
}

def displayMagicCubeTip(){
    if(hideTips) return
    section(){
        magicCubeText = 'MagicCubes are sold by Xiaomi under the Aqara brand. They are, aptly, cubes (and perhaps magic). Actions supported are flip 90, flip 180, shake, \
rotate left, and rotate right. (Support for side up number to be added.) Each action can be set to control different devices and/or perform different actions. Actions include on, off, dim, \
brighten, and resum schedule. The "resume" option grants control back to a schedule if the schedule is overridden (see Pico app note for more info).\
Use cases:<br>\
        • Control a light by flipping the Cube.<br>\
        • Control multiple devices, such as having a lamp toggle with flip 90, another lamp toggle with flip 180, and a ceiling fan toggle with shake.<br>\
        • When turning on a bedroom lamp, turn off the living room (or porch) light<br>\
        • Control light brightness with rotate right (brighten) and left (dim) (like a volume knob)<br>\
        • Control a (smart) media player volume... like a volume knob, as well as power, skip track, etc.<br>\
        • Train a pet to flip it to indicate to be let outside (notifications not yet supported).'
        displayInfo(magicCubeText)
    }
}

def checkLog(logType, logLevel = 0){
    if(!logLevel) logLevel = getLogLevel()
    switch(logType) {
        case 'error':
        if(logLevel > 0) return true
        case 'warn':
        if(logLevel > 1) return true
        case 'info':
        if(logLevel > 2) return true
        case 'trace':
        if(logLevel > 3) return true
        case 'debug':
        if(logLevel > 4) return true
        break
    }
    return false
}

//message is the log message, and is not required
//type is the log type: error, warn, info, debug, or trace, not required; defaults to trace
def putLog(lineNumber, logType, message, appLabel = null, logLevel = null, fromChild = false){
    if(logLevel != null && getLogLevel() > logLevel) logLevel = getLogLevel()
    if(logLevel == null) logLevel = getLogLevel()
    if(!checkLog(logType, logLevel)) return

    // Child calls arrive already converted; parent calls pass an Exception
    if(lineNumber instanceof Exception) lineNumber = getExceptionMessageWithLine(lineNumber).substring(34)     // remove "java.lang.Exception: null on line"
  
    def text
    if(fromChild) text = '[' + appLabel + ' :: ' + lineNumber + '] -- ' + message
    if(!fromChild && appLabel) text = '[Master :: ' + lineNumber + ' (' + appLabel + ')] -- ' + message
    if(!fromChild && !appLabel)  text = '[Master :: ' + lineNumber + '] -- ' + message

    if(logType == 'error') text = '<font color="red">' + text + '</font>'
    if(logType == 'warn') text = '<font color="brown">' + text + '</font>'

    switch(logType) {
        case 'error':
        log.error(text)
        return
        case 'warn':
        log.warn(text)
        return
        case 'info':
        log.info(text)
        return
        case 'debug':
        log.debug(text)
        return
        case 'trace':
        log.trace(text)
    }
}
