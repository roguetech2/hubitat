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
*  Version: 0.4.2.1
*
***********************************************************************************************************************/

// Allow units with minutes/seconds/hours?
// Change 'color temperature' to 'CCT (color temperature)' with incomplete, and just 'CCT' with complete
// Make sure brightness/color works without device "action"
// Make sure mode works without any output device or device "action"
// Claify device action in UI as changing device state
// Add system functions (reboot, shutdown [with warning], etc[?])
// With time offsetting (to stagger apps triggering simultaneously), use random numbers
// Review time offsets to make sure they do whatever was intended (specifically, setStopSchedule increments 1 day, but might should be 1.5s like setStartSchedule?)
// With schedule activeAtStart, but becomes active, what should happen at stop including with mode etc.? If people are not home when it starts, and people arrive home, should stop do nothing for both device states and mode?
// Clean up sensor entry points, separate scheduled functions from non-scheduled functions
// Add warnings for zero value brightness, hue, and sat
// Set direction selection options to use inputed values (rather than "90, 91, 92 ... 270, 271, 272")
// CHange sensor to use color picker like pico and groovy (?)
// Enhance/complete formComplete checks

// Finish standardizing UI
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
    return 3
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
    childApps.each {Child->
        if(Child.label){
            if(Child.label.startsWith('Time - ')) scheduleCount++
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
}

// Returns true if level value is either valid or null
// Change this to validateBrightness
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
            putLog(366, 'error', "ERROR: Multiplier $value is not valid", appLabel)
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
    if(singleDevice) return singleDevice.hasCapability('ColorMode')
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
// Test state of a single switch
def checkIsOn(singleDevice, appLabel = app.label){
    // If no deviceState, set it
    stateValue = atomicState.'state'?."${singleDevice.id}"
    if(stateValue == 'on') return true
    if(stateValue == 'off') return false 
    if(singleDevice.currentValue('switch') == 'on') return true
}

// Used by Sensor
// Test state of a group of switches
// Return true if any are on
def checkAnyOnMulti(multiDevice, appLabel = app.label){
    if(!multiDevice) return
    multiDevice.any{singleDevice->
        if(checkIsOn(singleDevice, appLabel)) return true
    }
}

def checkAnyPeopleHome(multiDevice, appLabel = app.label){
    if(!multiDevice) return true
    multiDevice.any{singleDevice->
        if(singleDevice.currentPresence == 'present') return true
    }
}

def checkAllPeopleNotHome(multiDevice, appLabel = app.label){
    if(!multiDevice) return true
    returnValue = true
    multiDevice.any{it ->
        if(it.currentPresence == 'present') returnValue = false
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
def CONSTDeviceActionDelayMillis() { return 200 }       // Wait time between actions on same device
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
    if(action == 'lock') singleDevice.lock()
    if(action == 'unlock') singleDevice.unlock()
    putLog(582, 'info', '[' + singleDevice + '] ' + action + 'ed ', appLabel)
}

// setDeviceMulti passes to both setDeviceLevelMulti and setDeviceStateMulti
// setDeviceLevelMulti hands off to setDeviceLevelSingle
// setDeviceLevelMulti could be put inside setDeviceMulti
// but otherwise, setDeviceLevelMulti is needed separate from setDeviceLevelSingle for pausing per setting
def setDeviceMulti(multiDevice, appType = 'manual', appId, appLabel = app.label){
    if(!multiDevice) return

    setDeviceLevelMulti(multiDevice, 'brightness', appType, appId, appLabel)
    setDeviceStateMulti(multiDevice, appType, appId, appLabel)
    setDeviceLevelMulti(multiDevice, 'saturation', appType, appId, appLabel)
    setDeviceLevelMulti(multiDevice, 'hue', appType, appId, appLabel)
    setDeviceLevelMulti(multiDevice, 'colorTemperature', appType, appId, appLabel)
}

def setDeviceSingle(singleDevice, appType = 'manual', appId, appLabel = app.label){
    if(!singleDevice) return

    // brightness
    def newLevel = getDeviceLevelSingleChange(singleDevice, 'brightness', appLabel)
    if(newLevel){
        pauseActions()
        setDeviceLevelSingle(singleDevice, 'brightness', newLevel, appType, appId, appLabel)
    }
    // saturation
    newLevel = getDeviceLevelSingleChange(singleDevice, 'saturation', appLabel)
    if(newLevel){
        pauseActions()
        setDeviceLevelSingle(singleDevice, 'saturation', newLevel, appType, appId, appLabel)
    }
    // hue
    newLevel = getDeviceLevelSingleChange(singleDevice, 'hue', appLabel)
    if(newLevel){
        pauseActions()
        setDeviceLevelSingle(singleDevice, 'hue', newLevel, appType, appId, appLabel)
    }
    // temperature
    newLevel = getDeviceLevelSingleChange(singleDevice, 'colorTemperature', appLabel)
    if(newLevel){
        pauseActions()
        setDeviceLevelSingle(singleDevice, 'colorTemperature', newLevel, appType, appId, appLabel)
    }
    if(getDeviceStateChangeSingle(singleDevice, appLabel)){
        pauseActions()
        setDeviceStateSingle(singleDevice, appType, appId, appLabel)
    }
}

def setDeviceLevelMulti(multiDevice, levelType, appType, appId, appLabel = app.label){
    multiDevice.each{singleDevice->
        def newLevel = getDeviceLevelSingleChange(singleDevice, levelType, appLabel)
        if(newLevel){
            pauseActions()
            setDeviceLevelSingle(singleDevice, levelType, newLevel, appType, appId, appLabel)
        }
    }
}

// If any, return value of new level
// Used to determine if a change is occuring for pausing execution
def getDeviceLevelSingleChange(singleDevice, levelType, appLabel = app.label){
    if(!singleDevice) return
    
    def stateValue = atomicState.'state'?."${singleDevice.id}"
    if(!stateValue) return       // Should set state to current device state?
    if(stateValue == 'off') return
    
    if(levelType == 'brightness' && !checkIsDimmable(singleDevice, appLabel)) return
    if(levelType == 'colorTemperature' && !checkIsColorTemperature(singleDevice, appLabel)) return
    if(levelType == 'hue' && !checkIsColor(singleDevice, appLabel)) return
    if(levelType == 'saturation' && !checkIsColor(singleDevice, appLabel)) return

    if(levelType == 'colorTemperature'){
        if(atomicState.'nonSchedule'?."${singleDevice.id}"?.'hue') return
        if(atomicState.'nonSchedule'?."${singleDevice.id}"?.'saturation') return
        if(atomicState.'schedule'?."${singleDevice.id}"?.'hue') return
        if(atomicState.'schedule'?."${singleDevice.id}"?.'saturation') return
    }
    
    // Need to somehow get the default into nonSchedule? Otherwise, it gets set on capture
    newLevel = getCurrentLevelFromTableOrDefault(singleDevice, levelType, appLabel)
    
    if(!newLevel) return
    
    if(singleDevice.currentValue('switch') == 'on'){
        if(!checkLevelDifferent(getCurrentLevelFromDevice(singleDevice, levelType, appLabel), newLevel, levelType, appLabel)) return
    }
    return newLevel
}

def setDeviceLevelSingle(singleDevice, levelType, newLevel, appType, appId, appLabel = app.label){
    if(!newLevel) return
    if(levelType == 'brightness'){
        checkFan = checkIsFan(singleDevice, appLabel)
        if(checkFan) singleDevice.setSpeed(newLevel)        // Need to see about computing fan speed based on newLevel using device.supportedFanSpeeds
        if(!checkFan) singleDevice.setLevel(newLevel)
    }
    if(levelType == 'colorTemperature') singleDevice.setColorTemperature(newLevel)
    if(levelType == 'hue') singleDevice.setHue(convertHueValueToDefault(newLevel, appLabel))
    if(levelType == 'saturation') singleDevice.setSaturation(newLevel)
    
    setPriorEvent(singleDevice.id, levelType, newLevel, appId, appLabel)
    setDeviceLastChangedApp(singleDevice.id, appType, appId, appLabel)
    putLog(687, 'debug', 'Set [' + singleDevice + '] ' + levelType + ' to ' + newLevel, appLabel)
    return true
}

def setDeviceStateMulti(multiDevice, appType = 'manual', appId, appLabel = app.label){
    multiDevice.each{singleDevice->
        if(getDeviceStateChangeSingle(singleDevice, appLabel)){
            setDeviceStateSingle(singleDevice, appType, appId, appLabel)
            pauseActions()
        }
    }
}

def getDeviceStateChangeSingle(singleDevice, appLabel = app.label){
    def stateValue = atomicState.'state'?."${singleDevice.id}"
    if(!stateValue) return
    if(singleDevice.currentValue('switch') == stateValue) return
    return true
}

def setDeviceStateSingle(singleDevice, appType = 'manual', appId, appLabel = app.label){
    def stateValue = atomicState.'state'?."${singleDevice.id}"
    if(stateValue == 'on') singleDevice.on()
    if(stateValue == 'off') {
        singleDevice.off()
        // clear state settings
        clearTableByDeviceAndAppId(singleDevice.id, 'nonSchedule', appId, appLabel)
    }
    putLog(715, 'info', 'Turned [' + singleDevice + '] ' + stateValue + '.', appLabel)
    if(stateValue == 'on' || stateValue == 'off') {
        setPriorEvent(singleDevice.id, 'state', stateValue, appId, appLabel)
    	setDeviceLastChangedApp(singleDevice.id, appType, appId, appLabel)
    }
    return true
}

def getCubeSide(singleDeviceId, eventId, eventValue, appLabel = app.label){
    if(!eventValue.isNumber()) return
    def all = [:]
    if(atomicState?.cube) all = atomicState.cube
    def entry = [:]
    if(all?."${singleDeviceId}") entry = all."${singleDeviceId}"

    if(entry?.eventId && entry?.eventId != eventId){
        entry = [eventId: eventId, prior: entry.current, current: convertToInteger(eventValue)]
        all."${singleDeviceId}" = entry
        atomicState.cube = all
    }
    if(!entry?.eventId) {
        entry = [eventId: eventId, prior: 0, current: convertToInteger(eventValue)]
        all."${singleDeviceId}" = entry
        atomicState.cube = all
    }
    return convertToInteger(entry.prior)
}

def changeMode(mode, appLabel = app.label){
    if(location.mode == mode) return
    def message = 'Changed Mode from ' + location.mode + ' to ' + mode + '.'
    pauseActions()
    setLocationMode(mode)
    putLog(748, 'debug', message, appLabel)
}

// Send SMS text message to $phone with $message
//SMS IS NO LONGER SUPPORTED
// Needs to be rewritten fro whatever supported method(s)
/*
def sendPushNotification(phone, message, appLabel = app.label){
    def now = new Date().getTime()
    def seconds = (now - atomicState.contactLastNotification) / 1000
    if(seconds < 361) {
        putLog(759, 'info', 'Did not send push notice for ' + evt.displayName + ' ' + evt.value + 'due to notification sent ' + seconds + ' ago.', appLabel)
        return
    }
    pauseActions()
    atomicState.contactLastNotification = now
    speechDevice.find{it ->
        if(it.id == deviceId) {
            if(it.deviceNotification(message)) putLog(766, 'debug', 'Sent phone message to ' + phone + ' "' + message + '"', appLabel)
        }
    }
}

def sendVoiceNotification(deviceId, message, appLabel = app.label){
    if(!deviceId)  return
    pauseActions()
    speechDevice.find{it ->
        if(it.id == deviceId) {
            if(it.speak(message)) putLog(776, 'debug', 'Played voice message on ' + deviceId + ' "' + message + '"', appLabel)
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

def getCurrentLevelFromTable(singleDeviceId, type, appLabel = app.label){
    def nonScheduleValue = atomicState?.'nonSchedule'?."${singleDeviceId}"?."${type}"
    if(nonScheduleValue) return nonScheduleValue
    def scheduleValue = atomicState?.'schedule'?."${singleDeviceId}"?."${type}"
    if(scheduleValue) return scheduleValue
}

// Call when writting to the device
def convertHueValueToDefault(hueValue, appLabel = app.label){
    if(hueValue == null) return
    if(settings['hiRezHue']) return hueValue
    return Math.round(hueValue / 3.6) as Integer
}

// Call when reading from the device
def convertHueValueFromDefault(hueValue, appLabel = app.label){
    if(hueValue == null) return
    if(settings['hiRezHue']) returnValue = hueValue
    returnValue = Math.round(hueValue * 3.6) as Integer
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

def setDeviceLastChangedApp(singleDeviceId, appType, appId, appLabel = app.label){
    def tempMap = [:]
    if(atomicState?.'stateChangeApp') tempMap = atomicState?.'stateChangeApp'
    tempMap."${singleDeviceId}" = [(appType): appId]
    atomicState.'stateChangeApp' = tempMap
}

// Used by sensor for ignoring by app type, per user settings
def getDeviceLastChangedAppType(singleDeviceId, appLabel = app.label){
    changedAppId = atomicState?.'stateChangeApp'?."${singleDeviceId}"
    if(changedAppId instanceof Map) return changedAppId.keySet()?.first()
    return changedAppId
}

def getCurrentLevelFromDevice(singleDevice, levelType, appLabel = app.label){
    if(levelType == 'switch') return singleDevice.currentValue('switch')
    if(levelType == 'brightness' && checkIsFan(singleDevice, appLabel)) return singleDevice.currentValue('speed')
    if(levelType == 'brightness') return singleDevice.currentValue('level')
    if(levelType == 'colorTemperature') return singleDevice.currentValue('colorTemperature')
    if(levelType == 'hue') return convertHueValueFromDefault(singleDevice.currentValue('hue'), appLabel)
    if(levelType == 'saturation') return singleDevice.currentValue('saturation')
}

// Records events submitted by apps, so the resulting events aren't captured as "manual"
def setPriorEvent(singleDeviceId, levelType, newLevel, appId, appLabel = app.label){
    def allMap = [:]
    if(atomicState?.'priorEvents') allMap = atomicState.'priorEvents'
    nowMillis = now()
    def cleaned = [:]
    allMap.each{ deviceKey, levels ->
        def keep = levels.findAll{ type, entry ->
            entry?.'time' != null && (nowMillis - entry.'time') < (CONSTExpectedEventMilli() * 2)
        }
        if(keep) cleaned[deviceKey] = keep
     }
    allMap = cleaned
    if(!allMap?."${singleDeviceId}") allMap."${singleDeviceId}" = [:]
    if(!allMap?."${singleDeviceId}"?."${levelType}") allMap."${singleDeviceId}"."${levelType}" = [:]
    allMap."${singleDeviceId}"."${levelType}" = ['appSetLevel': newLevel.toString(), 'time': nowMillis, 'appId': appId]
    atomicState.'priorEvents' = allMap
}

// Used for tracking captured changes
// Return true if the event is from the app
// eventValue is the intercepted event.value (if zero, +1 done prior to function call)
def checkPriorEvent(singleDeviceId, levelType, eventValue, appId, appLabel = app.label){
    def priorEvent = atomicState?.'priorEvents'?."${singleDeviceId}"?."${levelType}"
    if(!priorEvent) return false
    if(now() - priorEvent.'time' > CONSTExpectedEventMilli()) return false
    def valueIsNumeric = false
    if(eventValue instanceof Number) valueIsNumeric = true
    if(eventValue instanceof CharSequence && eventValue.toString().isNumber()) valueIsNumeric = true
    if(!valueIsNumeric && eventValue?.toString() == priorEvent.'appSetLevel'?.toString()) return true
    if(!checkLevelDifferent(eventValue, priorEvent.'appSetLevel', levelType, appLabel = app.label)) return true

    return false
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

def resumeDeviceScheduleMulti(multiDevice, appLabel = app.label){
    if(!multiDevice) return
    multiDevice.each{singleDevice->
        clearNonScheduleDeviceSetting(singleDevice.id, appLabel)
// Should turn off device if no schedule
// How to update state table from parent with child knowing its off?
// Child could pull schedule but not sure if there's a function to determine if schedule
    }
}

def clearNonScheduleDeviceSetting(singleDeviceId, appLabel = app.label){
    if(!singleDeviceId) return
    if(!atomicState.'nonSchedule'?."${singleDeviceId}") return

    def newVar = atomicState.'nonSchedule'
    def toRemove = []
    newVar?."${singleDeviceId}".each{key, value -> 
        toRemove.add(key)
    }
    toRemove.each{newVar."${singleDeviceId}".remove(it)}
    atomicState.'nonSchedule' = newVar
}

def getStateMapSingle(singleDevice, action, appLabel = app.label){
    if(!action) return
    if(!singleDevice) return
    if(action != 'on' && action != 'off' && action != 'toggle') return
    
    if(action == 'toggle'){
        action = 'on'
        def stateValue = atomicState?.'state'?."${singleDevice.id}"
        if(!stateValue) {
            if(singleDevice.currentValue('switch') == 'on') action = 'off'
        }
        if(stateValue == 'on') action = 'off'
    }
    return action    // appLabel used by sensor
}

def updateTableCapturedState(singleDevice, action, appType = 'manual', appId, appLabel = app.label){
    def stateValue = atomicState?.'state'?."${singleDevice.id}"
    if(stateValue == action) return
    if(action != 'on' && action != 'off') return
    putLog(968, 'trace', '[' + singleDevice + '] captured state ' + action + ' (table showed ' + stateValue + '; actually was ' + singleDevice.currentState('switch') + ')', appLabel)
    def stateMap = getStateMapSingle(singleDevice, action, appLabel)
    mergeMapToTableSingle(singleDevice, 'state', stateMap, appLabel)
    if(action == 'on') setDeviceSingle(singleDevice, appType, appId, appLabel)    // With device on, set levels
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

//Not used by Pico or Cube
def mergeMapToTableMulti(multiDevice, oldTableName, newMap, appLabel = app.label){
    if(!multiDevice) return
    if(!newMap) return
    multiDevice.each{singleDevice ->
        mergeMapToTableSingle(singleDevice, oldTableName, newMap, appLabel)
    }
}

// newMap in format of [[type:'brightness/colorTemperature/saturation/hue', time:datetime as long, stopTime:datetime as long, addId:nnnn, appType:string], ETC]
// Needs to rewrite atomicState dueto Hubitat fuckery
def mergeMapToTableSingle(singleDevice, oldTableName, newMap, appLabel = app.label){
    if(!singleDevice) return
    if(!newMap) return
    
    if(oldTableName != 'state' && oldTableName != 'nonSchedule' && oldTableName != 'schedule' && oldTableName != 'incremental') {
        putLog(1001, 'error', 'Invalid table name ' + oldTableName + ' sent to mergeMapToTableSingle (ignore if new install)', appLabel)
        return
    }
    def newTableName = oldTableName
    if(oldTableName == 'incremental') newTableName = 'schedule'

    def tempMap = [:]
    if(atomicState?."${newTableName}") tempMap = atomicState?."${newTableName}"
    if(newTableName == 'state') {
        tempMap."${singleDevice.id}" = newMap
        atomicState."${newTableName}" =  tempMap
        return true
    }
    if(!tempMap?."${singleDevice.id}") tempMap[(singleDevice.id)] = [:]
    newMap.each{newKey, newValue->
        if(newKey == 'brightness' && !checkIsDimmable(singleDevice)) return
        if(newKey in ['hue', 'saturation'] && !checkIsColor(singleDevice)) return
        if(newKey == 'colorTemperature' && !checkIsColorTemperature(singleDevice)) return
        tempMap."${singleDevice.id}"."${newKey}" = newValue
        if(oldTableName == 'schedule') clearTableByDeviceAndType(singleDevice.id, 'nonSchedule', newKey, appLabel)    //On schedule start, clear non-schedule
    }
    atomicState."${newTableName}" = tempMap
}

// clearTableByDeviceAndAppId, clearTableByDeviceAndType and clearTableByAppId need to clear 'expected' (see setPriorEvent())
def clearTableByDeviceAndAppId(singleDeviceId, tableName, appId, appLabel = app.label){
    if(!singleDeviceId) return
    if(!atomicState?."${tableName}"?."${singleDeviceId}") return
    // if schedule, need to loop through and delete only itself (appLabel)
    def newVar = atomicState?."${tableName}"
    if(!newVar) newVar = [:]
    if(tableName == 'schedule') {
        toRemove = []
        newVar?."${singleDeviceId}".each{key, value -> 
            if(value == appId) {
                toRemove.add(key)
            }
        }

        toRemove.each{newVar."${singleDeviceId}".remove(it)}
        atomicState.'schedule' = newVar.findAll{ it.value!=[:] }
        return true
    }
    newVar.remove(singleDeviceId)
    atomicState."${tableName}" = newVar.findAll{ it.value!=[:] }
    return true
}

def clearTableByDeviceAndType(singleDeviceId, tableName, type, appLabel = app.label){
    if(!singleDeviceId) return
    if(!atomicState?."${tableName}"?."${singleDeviceId}"?."${type}") return
    def newVar = atomicState?."${tableName}"
    if(!newVar) newVar = [:]
    newVar."${singleDeviceId}".remove(type)
    atomicState."${tableName}" = newVar.findAll{ it.value!=[:] }
    return true
}

def clearTableByAppId(tableName, appId, appLabel = app.label){
    newVar = atomicState?."${tableName}"
    if(!newVar) newVar = [:]
    newVar?.each{key, value ->      // Devices
        toRemove = []
        newVar?."${key}".each{key2, value2 -> // Levels
            if(value2 instanceof Map && value2?.'appId'){
                if(value2?.'appId' == appId) {
                    toRemove.add(key2)
                }
            }
        }
        toRemove.each{newVar."${key}".remove(it)}
    }
    atomicState."${tableName}" = newVar.findAll{ it.value!=[:] }
    return true
}

def updateTableCapturedLevel(singleDevice, levelType, newLevel, appLabel = app.label){
    if(newLevel == null) return
    def tableLevel = atomicState?.'nonSchedule'?."${singleDevice.id}"?."${levelType}"
    if(!tableLevel) tableLevel = atomicState?.'schedule'?."${singleDevice.id}"?."${levelType}"?.'currentLevel'

    if(!tableLevel){      // Exclude defaults (or maybe capture them as nonSchedule? Or have a separate table for them?)
        if(levelType == 'brightness') tableLevel = CONSTDeviceDefaultBrightness()
        if(levelType == 'colorTemperature') tableLevel = CONSTDeviceDefaultColorTemperature()
        if(levelType == 'saturation') tableLevel = 100
    }
    
    if(!checkLevelDifferent(tableLevel,newLevel,levelType,appLabel)) return
    putLog(1089, 'trace', '[Device Id: ' + singleDevice.id + '] captured ' + levelType + ' to ' + newLevel + ' (current/table/default was ' + tableLevel + ')', appLabel)
    
    if(newLevel == 0) newLevel++
    def levelMap = [(levelType):newLevel]
    mergeMapToTableSingle(singleDevice, 'nonSchedule', levelMap, appLabel)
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

// pauseActions is called AFTER a device change is made
// Maybe this should be per device, not per app/action - but tracking that would take too much computing time
def pauseActions(appLabel = app.label){
    lastAction = atomicState.'lastActionTime'
    if(!lastAction) lastAction = 0
    if((lastAction + CONSTDeviceActionDelayMillis()) < now()) {
        atomicState.'lastActionTime' = now()
        return        // No delay required
    }

    delayTime = CONSTDeviceActionDelayMillis() - (now() - lastAction)
    putLog(1294, 'debug', 'Pausing execution: ' + delayTime + 'ms', appLabel)
    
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

    def daysInMonth = [
        31,
        isLeapYear(year) ? 29 : 28,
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
    def daysInYear = isLeapYear(year) ? 366 : 365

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
        listOfDays.addAll(getDaysInRange(firstDate, secondDate, currentYear))
        if(listOfDays.isEmpty()) {
            atomicState.dateErrors += 'Warning: Invalid date range "' + dateString + '".<br>'
            return null
        }

        // start of year, 1/1-second
        firstDate = getCalendar(currentYear, 1, 1, timeZone)
        secondDate = getCalendar(currentYear, secondParts.month, secondParts.day, timeZone)
        listOfDays.addAll(getDaysInRange(firstDate, secondDate, currentYear))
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

//lineNumber should be a number, but can be text
//message is the log message, and is not required
//type is the log type: error, warn, info, debug, or trace, not required; defaults to trace
def putLog(lineNumber, logType, message, appLabel = null, logLevel = null, isChild = false){
    if(logLevel != null && getLogLevel() > logLevel) logLevel = getLogLevel()	// Override lower child level with parent
    if(logLevel == null) logLevel = getLogLevel()
    if(!checkLog(logType, logLevel)) return 
    
    if(!isChild) text = '[' + appLabel + ' :: ' + lineNumber + '] -- ' + message     // Log directly from child app
    if(isChild && !appLabel) text = '[Master :: ' + lineNumber + '] -- ' + message        // Within parent, and not called from app
    if(isChild && appLabel) text = '[' + appLabel + '] [Master :: ' + lineNumber + '] -- ' + message        // Within parent, but called from app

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
