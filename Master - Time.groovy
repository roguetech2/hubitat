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
*  Name: Master - Time
*  Source: https://github.com/roguetech2/hubitat/edit/master/Master%20-%20Time.groovy
*  Version: 0.7.3.2
*
***********************************************************************************************************************/


definition(
    name: 'Master - Time',
    namespace: 'master',
    author: 'roguetech',
    description: 'Schedules, times and default settings',
    parent: 'master:Master',
    category: 'Convenience',
    importUrl: 'https://raw.githubusercontent.com/roguetech2/hubitat/master/Master%20-%20Time.groovy',
    iconUrl: 'http://cdn.device-icons.smartthings.com/Office/office6-icn@2x.png',
    iconX2Url: 'http://cdn.device-icons.smartthings.com/Office/office6-icn@2x.png'
)

// logLevel sets number of log messages
// 0 for none
// 1 for errors only
// 2 for warnings + errors
// 3 for info + errors + warnings
// 4 for trace + info + errors + warnings
// 5 for debug + trace + info + errors + warnings
// 6 for debug + trace + info + errors + warnings + UI field labels
def getLogLevel(){
    return 3
}


preferences {
    if(!settings) settings = [:]
    thisAppType = getAppType()
    thisDescription = 'schedule'        // Used with schedule, people, ifMode
    thisDescriptionPlural = 'schedule'
    setUILinks()

    anyErrors = false
    
    ttime = [:]		//Complete is all fields entered, valid is complete with all fields valid, time is actual time
    ttime['start'] = [:]
    ttime['stop'] = [:]
    ttime['start']['dateTime'] = getBaseTime('start')
    ttime['start']['valid'] = checkTimeValid('start')
    ttime['stop']['dateTime'] = getBaseTime('stop')
    ttime['stop']['valid'] = checkTimeValid('stop')
    if(getParent()) ttime['start']['time'] = parent.getTimeOfDayInMillis(ttime['start']['dateTime'], app.label)
    if(getParent()) ttime['stop']['time'] = parent.getTimeOfDayInMillis(ttime['stop']['dateTime'], app.label)
    
    install = formComplete()
    
    page(name: 'setup', install: install, uninstall: true) {
        if(!app.label){
            section(){
                displayNameOption()
            }
        } 
        if(app.label){
            if(!settings) settings = [:]
            

            deviceCount = getDeviceCount(settings['outputDevice'])
            section(){
                displayNameOption()
                displayAdvancedOption()
                displayOutputDeviceOption()
            }
            displayScheduleSection()
            section(){}
            displayActionOption()
            displayLevelsOption('brightness')
            displayLevelsOption('colorTemperature')
            displayColorOption()
            displayChangeModeOption()
            section(){}
            displayPeopleOption()
            displayIfModeOption()
        }
    }
}

/* ************************************************** */
/* TO-DO: Test for schedule spanning two days, but    */
/* scheduled for specific days;                       */
/* Warn that progressive changes may not work as      */
/* intended, and will not turn off on a non-scheduled */
/* day.                                               */
/* ************************************************** */
/* ************************************************** */
/* TO-DO: Add warning for if time span is small and   */
/* changes are large, where change will not be        */
/* smooth.                                            */
/* ************************************************** */

// Display functions
def formComplete(){
    if(!app.label) return false
    if(!settings['startAction']) return false
    if(!settings['stopAction'] && settings['stopTimeType'] != 'none') return false
    if(!ttime['start']['valid']) return false
    if(!ttime['stop']['valid']) return false
    if(getParent() && !parent.validateLevels(settings['startBrightnessLevel'], 'brightness')) return false
    if(getParent() && !parent.validateLevels(settings['stopBrightnessLevel'], 'brightness')) return false
    if(getParent() && !parent.validateLevels(settings['startColorTemperatureLevel'], 'colorTemperature')) return false
    if(getParent() && !parent.validateLevels(settings['stopColorTemperatureLevel'], 'colorTemperature')) return false
    if(getParent() && !parent.validateLevels(settings['startSaturationLevel'], 'saturation')) return false
    if(getParent() && !parent.validateLevels(settings['stopSaturationLevel'], 'saturation')) return false
    if(getParent() && !parent.validateLevels(settings['startHueLevel'], 'hue')) return false
    if(getParent() && !parent.validateLevels(settings['stopHueLevel'], 'hue')) return false
    if(ttime['start']['dateTime'] && ttime['start']['dateTime'] == ttime['stop']['dateTime'] && stopAction && stopAction != 'none') return false
    if(getParent() && !validateColor()) return false
    if(compareDeviceLists(settings['ifPersonHome'], settings['ifPersonNotHome'])) return false
    return true
}

def validateLevels(startType){
    if(!getParent()) return true
    if(!parent.validateLevel(settings[startType + 'BrightnessLevel'])) return false
    if(!parent.validateColorTemperature(settings[startType + 'ColorTemperatureLevel'])) return false
    if(!parent.validateHue(settings[startType + 'HueLevel'])) return false
    if(!parent.validateSaturation(settings[startType + 'SaturationLevel'])) return false
    return true
}

def validateColor(){
    if(!getParent()) return true
    if(!settings['startHueLevel'] && settings['stopHueLevel']) return false
    if(!settings['startSaturationLevel'] && settings['stopSaturationLevel']) return false
    if(!parent.validateHue(settings['startHueLevel'])) return false
    if(!parent.validateHue(settings['stopHueLevel'])) return false
    if(!parent.validateSaturation(settings['startSaturationLevel'])) return false
    if(!parent.validateSaturation(settings['stopSaturationLevel'])) return false
    if(settings['startHueLevel'] && settings['stopHueLevel'] && settings['startHueLevel'] != settings['stopHueLevel'] && !settings['hueDirection']) return false
    return true
}

def getDeviceCount(device){
    if(!device) return 0
    return device.size()
}


// BEGIN start/stopBrightnessLevel, start/stopColorTemperatureLevel
def displayLevelsOption(levelType){
    if(levelType != 'brightness' && levelType != 'colorTemperature') return
    if(!ttime['start']['valid']) return
    if(!ttime['stop']['valid']) return
    
    def startValue = settings['start' + levelType.capitalize() + 'Level']
    def stopValue = settings['stop' + levelType.capitalize() + 'Level']

    hidden = true
    if(startValue && (!stopValue && ttime['stop']['dateTime'])) hidden = false
    if(!startValue && (stopValue && ttime['stop']['dateTime'])) hidden = false
    if(startValue && startValue == stopValue) hidden = false


    if(!parent.validateLevels(startValue, levelType, app.label)) hidden = false
    if(!parent.validateLevels(stopValue, levelType, app.label)) hidden = false

    if(levelType == 'brightness') {
        if(!parent.checkIsDimmableMulti(settings['outputDevice'])) return
        typeString = 'brightness'
        typeUnit = '%'
        typeRange = '1 to 100' + typeUnit
    }
    if(levelType == 'colorTemperature') {
        if(!parent.checkIsColorTemperatureMulti(settings['outputDevice'])) return
        typeString = 'color temperature'
        typeUnit = 'K'
        typeRange = parent.CONSTMinimumColorTemperature() + ' to ' + parent.CONSTMaximumColorTemperature() + typeUnit
    }

    def errorMessage = ''
    def warningMessage = ''
    if(!parent.validateLevels(startValue, levelType)) errorMessage = 'Start ' + typeString + ' must be from ' + typeRange + '. Correct start ' + typeString + '.'
    if(errorMessage) errorMessage += '<br>'
    if(!parent.validateLevels(stopValue, levelType)) errorMessage += 'Stop ' + typeString + ' must be from ' + typeRange + '. Correct stop ' + typeString + '.'
    if(startValue && startValue == stopValue) warningMessage = 'Starting and ending ' + typeString + ' are both set to ' + startValue + '. This won\'t hurt anything, but the Stop ' + typeString + ' setting won\'t actually <i>do</i> anything.'
    if(errorMessage || warningMessage) hidden = false

    sectionTitle = getActionSectionTitle(levelType, typeString, typeUnit)

    if(levelType == 'brightness') infoMessage = getBrightnessLevelInfoMessage(levelType)
    if(levelType == 'colorTemperature') infoMessage = getColorTemperatureLevelInfoMessage(levelType)
    section(hideable: true, hidden: hidden, sectionTitle){
        displayOutputMessages('error', errorMessage)
        displayOutputMessages('warning',warningMessage)
        displayLevelsField(levelType,'start')
        displayLevelsField(levelType,'stop')
        displayOutputMessages('info', infoMessage)
    }
}
def getActionSectionTitle(levelType, typeString, typeUnit){
    def startValue = settings['start' + levelType.capitalize() + 'Level']
    def stopValue = settings['stop' + levelType.capitalize() + 'Level']
    def sectionTitle = ''
    if(!startValue && !stopValue) sectionTitle = 'Click to set ' + typeString + ' (optional)'
    if(startValue && (!stopValue || startValue == stopValue)) sectionTitle = '<b>On start, set ' + typeString + ' to ' + startValue + typeUnit + '</b>'
    if(stopValue && !startValue) sectionTitle += '<b>On stop, set ' + typeString + ' to ' + stopValue + typeUnit + '</b>'
    if(startValue && stopValue && startValue != stopValue) sectionTitle = '<b>Start to end: Change ' + typeString + ' from ' + startValue + typeUnit + ' to ' + stopValue + typeUnit + '</b>'
    return sectionTitle
}
def getBrightnessLevelInfoMessage(levelType){
    def startValue = settings['start' + levelType.capitalize() + 'Level']
    def stopValue = settings['stop' + levelType.capitalize() + 'Level']
    typeString = 'brightness'
    typeUnit = '%'
    typeRange = '1 to 100' + typeUnit
    //Both entered
    message = typeString.capitalize() + ' is percentage from ' + typeRange + '. It will transition from ' + startValue + typeUnit + ' to ' + stopValue + typeUnit + ' ' + typeString + ' over the duration of the schedule.'
    //Neither entered
    if(!startValue && (!stopValue && ttime['stop']['dateTime'])) message = 'Enter the percentage of ' + typeString + ' from ' + typeRange + ' where 0' + typeUnit + ' is off, and 100' + typeUnit + ' is maximum.'
    //One entered
    if(!startValue && stopValue) message = typeString.capitalize() + ' is percentage from ' + typeRange + '. If entering both starting and stopping ' + typeString + ', it will transition from start level to ' + stopValue + typeUnit + ' over the duration of the schedule.'
    if(startValue && (!stopValue && ttime['stop']['dateTime'])) message = typeString.capitalize() + ' is percentage from ' + typeRange + '. If entering both starting and stopping ' + typeString + ', it will transition from ' + startValue + typeUnit + ' to stop ' + typeString + ' over the duration of the schedule.'
    return message
}
def getColorTemperatureLevelInfoMessage(levelType){
    def startValue = settings['start' + levelType.capitalize() + 'Level']
    def stopValue = settings['stop' + levelType.capitalize() + 'Level']
    typeString = 'color temperature'
    typeUnit = 'K'
    typeRange = parent.CONSTMinimumColorTemperature() + ' to ' + parent.CONSTMaximumColorTemperature() + typeUnit
    //Both entered
    message = typeString.capitalize() + ' is from ' + typeRange + ' where lower is more yellow and higher is more blue. It will transition from ' + startValue + typeUnit + ' to ' + stopValue + typeUnit + ' ' + typeString + ' over the duration of the schedule.'
    //Neither entered
    if(!startValue && (!stopValue && ttime['stop']['dateTime'])) message = typeString.capitalize() + ' is from ' + typeRange + ' where lower is more yellow and higher is more blue; 3000' + typeUnit + ' is warm white, 4000' + typeUnit + ' is cool white, and 5000' + typeUnit + ' is daylight.'
    //One entered
    if(!startValue && stopValue) message = typeString.capitalize() + ' is from ' + typeRange + ' where lower is more yellow and higher is more blue. If entering both starting and stopping ' + typeString + ', it will transition from start level to ' + stopValue + typeUnit + ' over the duration of the schedule.'
    if(startValue && (!stopValue && ttime['stop']['dateTime'])) message = typeString.capitalize() + ' is from ' + typeRange + ' where lower is more yellow and higher is more blue. If entering both starting and stopping ' + typeString + ', it will transition from ' + startValue + typeUnit + ' to stop ' + typeString + ' over the duration of the schedule.'
    return message
}
// END start/stopBrightnessLevel, start/stopColorTemperatureLevel

// Used for brightness, color temp, hue and sat
def displayLevelsField(levelType, startType){
    if(!['brightness','colorTemperature','hue','saturation'].contains(levelType)) return
    if(!ttime[startType]['valid']) return
    if(startType == 'stop' && !settings['start' + levelType.capitalize() + 'Level']) return
    if(settings[startType + 'Action'] == 'off') return
    
    if(startType == 'start' && settings['startAction'] == 'off'){
        paragraph('', width:6)
        return
    }
    typeString = 'brightness'
    if(levelType == 'colorTemperature') typeString = 'color temperature'
    if(levelType == 'hue') typeString = 'hue'
    if(levelType == 'saturation') typeString = 'saturation'

    fieldName = startType + levelType.capitalize() + 'Level'
    unitString = ''
    if(levelType == 'hue') unitString = ' (in 360 degrees)'
    fieldTitle = 'Set ' + typeString + ' at start' + unitString + ':'
    if(startType == 'stop') fieldTitle = 'Transition to ' + typeString + ' until stop:'
    fieldWidth = 12
    if(settings['start' + levelType.capitalize() + 'Level']) fieldWidth = 6
    if(!ttime['stop']['dateTime']) fieldWidth = 12
    if(levelType == 'hue' && settings['startHueLevel'] && settings['stopHueLevel']) fieldWidth = 4
    fieldTitle = addFieldName(fieldTitle, fieldName)
    input fieldName, 'number', title: fieldTitle, width: fieldWidth, submitOnChange:true
}

def displayColorOption(startType){
    if(!getParent() || !parent.checkIsColorMulti(settings['outputDevice'])) return
    if(!ttime['start']['valid']) return
    if(!ttime['stop']['valid']) return
    if(settings['startAction'] == 'off' && settings['stopAction'] == 'off') return

    typeUnit = '°'

    hidden = true
    if(!validateColor()) hidden = false
    if(settings['startHueLevel'] && (!settings['stopHueLevel'] && ttime['stop']['dateTime'])) hidden = false
    if(settings['startSaturationLevel'] && (!settings['stopSaturationLevel'] && ttime['stop']['dateTime'])) hidden = false

    section(hideable: true, hidden: hidden, getColorTitle()){
        def errorMessage = []
        if(!parent.validateHue(settings['startHueLevel'])) errorMessage += 'Start hue must be from 1 to 360. Correct start hue.'
        if(!parent.validateSaturation(settings['startSaturationLevel'])) errorMessage += 'Start saturation must be from 1 to 100. Correct start saturation.'
        if(!parent.validateHue(settings['stopHueLevel'])) errorMessage += 'Stop hue must be from 1 to 360. Correct stop hue.'
        if(!parent.validateSaturation(settings['stopSaturationLevel'])) errorMessage += 'Stop saturation must be from 1 to 100. Correct stop saturation.'
        
        def warningMessage = []
        if(settings['startHueLevel'] && settings['startHueLevel'] == settings['stopHueLevel']) warningMessage += 'Starting and ending hue are both set to ' + settings['startHueLevel'] + '. This won\'t hurt anything, but the Stop hue setting won\'t actually <i>do</i> anything.'
        if(settings['startSaturationLevel'] && settings['startSaturationLevel'] == settings['stopSaturationLevel']) warningMessage += 'Starting and ending saturation are both set to ' + settings['startSaturationLevel'] + '. This won\'t hurt anything, but the Stop saturation setting won\'t actually <i>do</i> anything.'

        displayOutputMessages('error', errorMessage)
        displayOutputMessages('warning', warningMessage)
        
        displayLevelsField('hue', 'start')
        displayLevelsField('hue', 'stop')
        displayHueDirection()
        
        if(settings['startHueLevel'] && settings['stopHueLevel']){
            if(settings['hueDirection']) message = 'Red = 1 hue (and 360). Orange = 29; yellow = 58; green = 94; turquiose = 180; blue = 240; purple = 270 (may vary by device). Optional.'
            if(!settings['hueDirection']) message = 'Red = 1 hue (and 360). Orange = 29; yellow = 58; green = 94; turquiose = 180; blue = 240; purple = 270 (may vary by device). It will transition from starting to ending hue for the duration of the schedule. For "order", if for instance, a start value of 1 and stop value of 26 is entered, allows for chosing whether it would change from red to yellow then blue, or from red to purple, blue, then green. Optional.'
        }
        if(!settings['startHueLevel'] || !settings['stopHueLevel']){
            message = 'Hue is degrees from 1 to 360 around a color wheel, where red is 1 (and 360). Orange = 29; yellow = 58; green = 94; turquiose = 180; blue = 240; purple = 270 (may vary by device).'
            if(ttime['stop']['dateTime']) message += ' If entering both starting and ending hue, it will transition from starting to ending hue for the duration of the schedule.'
            message += ' Optional.'
        }
        if(parent.validateHue(settings['startHueLevel']) && parent.validateSaturation(settings['startSaturationLevel']) && parent.validateHue(settings['stopHueLevel']) && parent.validateSaturation(settings['stopSaturationLevel'])){
            displayOutputMessages('info', message)
        } else {
            displayOutputMessages('error', message)
        }
        displayLevelsField('saturation', 'start')
        displayLevelsField('saturation', 'stop')

        if(settings['startSaturationLevel'] && settings['stopSaturationLevel']) message = 'Saturation is the percentage amount of color tint displayed, from 1 to 100, where 1 is hardly any color tint and 100 is full color. If entering both starting and ending saturation, it will transition from starting to ending saturation for the duration of the schedule.'
        if(!settings['startSaturationLevel'] || !settings['stopSaturationLevel']){
            message = 'Saturation is the percentage amount of color tint displayed, from 1 to 100, where 1 is hardly any color tint and 100 is full color.'
            if(ttime['stop']['dateTime']) message += ' If entering both starting and ending saturation, it will transition from starting to ending saturation for the duration of the schedule.'
            message += ' Optional.'
        }
        displayOutputMessages('info', message)
    }
}

def displayHueDirection(){
    if(!settings['startHueLevel']) return
    if(!settings['stopHueLevel']) return
    if(!ttime['stop']['dateTime']) app.removeSetting('hueDirection')
    
    if(settings['startHueLevel'] == settings['stopHueLevel']){
        displayOutputMessages('warning', 'Start and stop Hue are the same value. Stop Hue will not have any affect.')
        return
    }

    // Should use actual start and stop values for tooltips
    if(settings['startHueLevel'] < settings['stopHueLevel']){
        forwardSequence = '90, 91, 92  ... 270, 271, 272'
        reverseSequence = '90, 89, 88 ... 2, 1, 360, 359 ... 270, 269, 268'
    }
    if(settings['startHueLevel'] > settings['stopHueLevel']){
        forwardSequence = '270, 271, 272 ... 359, 360, 1, 2 ... 90, 91, 92'
        reverseSequence = '270, 269, 268 ... 92, 91, 90'
    }

    fieldName = 'hueDirection'
    fieldTitle = 'Order to change hue:'
    if(!settings[fieldName]) fieldTitle = 'Which order to change hue?'
    fieldTitle = addFieldName(fieldTitle, fieldName)
    if(!settings[fieldName]) fieldTitle = displayOutputMessages('highlight', fieldTitle)
    input fieldName, 'enum', title: fieldTitle, width: 4, submitOnChange:true, options: ['forward': forwardSequence, 'reverse': reverseSequence]
}

def getColorTitle(){
    if(!settings['startHueLevel'] && !settings['stopHueLevel'] && !settings['startSaturationLevel'] && !settings['stopSaturationLevel'])  return 'Click to set color (hue and/or saturation) (optional)'
    typeUnit = '°'
    sectionTitle = ''
    
    if(settings['startHueLevel'] && !settings['stopHueLevel']) sectionTitle = '<b>On start, set hue to ' + settings['startHueLevel'] + typeUnit + '</b>'
    if(settings['stopHueLevel'] && !settings['startHueLevel']) sectionTitle = '<b>On stop, set hue to ' + settings['stopHueLevel'] + typeUnit + '</b>'
    if(settings['startHueLevel'] && settings['stopHueLevel']) sectionTitle = '<b>Start to end: Change hue from ' + settings['startHueLevel'] + typeUnit + ' to ' + settings['stopHueLevel'] + typeUnit + '</b>'
    if(settings['hueDirection'] == 'reverse') sectionTitle += '<b> (in reverse order)</b>'
    
    if(!settings['startSaturationLevel'] && !settings['stopSaturationLevel']) return sectionTitle + moreOptions
    
    if(settings['startHueLevel'] || settings['stopHueLevel']) sectionTitle += '<br>'
    if(settings['startSaturationLevel'] && !settings['stopSaturationLevel']) sectionTitle += '<b>On start, set saturation to ' + settings['startSaturationLevel'] + '%</b>'
    if(settings['stopSaturationLevel'] && !settings['startSaturationLevel']) sectionTitle += '<b>On stop, set saturation to ' + settings['stopSaturationLevel'] + '%</b>'
    if(settings['startSaturationLevel'] && settings['stopSaturationLevel']) sectionTitle += '<b>Start to end: Change saturation from ' + settings['startSaturationLevel'] + '% to ' + settings['stopSaturationLevel'] + '%</b>'

    if(!settings['startSaturationLevel'] || !settings['stopSaturationLevel']) return sectionTitle + moreOptions
    if(!validateColor()) return sectionTitle + moreOptions
    return sectionTitle
}

def displayChangeModeOption(){
    if(!ttime['start']['valid']) return
    if(!ttime['stop']['valid']) return
    if(!settings['advancedSetup']) return

    hidden = true
    if(settings['startMode'] && (!settings['stopMode'] && ttime['stop']['dateTime'])) hidden = false
    if(!settings['startMode'] && settings['stopMode']) hidden = false

    width = 12
    if(ttime['stop']['dateTime']) width = 6
    
    sectionTitle = ''
    if(!settings['startMode'] && !settings['stopMode']) sectionTitle = 'Click to set Mode change (optional)'
    if(settings['startMode']) sectionTitle = '<b>On start, set Mode ' + settings['startMode'] + '</b>'
    if(settings['startMode'] && settings['stopMode']) sectionTitle += '<br>'
    if(settings['stopMode']) sectionTitle += '<b>On stop, set Mode ' + settings['stopMode'] + '</b>'

    section(hideable: true, hidden: hidden, sectionTitle){
        displayModeField('start')
        displayModeField('stop')
    }
}

def displayModeField(startType){
    if(startType == 'stop' && !ttime['stop']['dateTime']) return
    fieldName = startType + 'Mode'
    fieldTitle = 'Set Hubitat\'s "Mode" on ' + startType + '?'
    if(settings['startMode']) fieldTitle = 'Set Hubitat\'s "Mode" on ' + startType + ':'
    fieldTitle = addFieldName(fieldTitle, fieldName)
    fieldWidth = 12
    if(ttime['stop']['dateTime']) fieldWidth = 6
    input fieldName, 'mode', title: fieldTitle, width: fieldWidth, submitOnChange:true
}

def compareDeviceLists(multiDevice1, multiDevice2){
    multiDevice1?.any{first->
        multiDevice2?.any{second->
            if(first.id == second.id) return true
        }
    }
}


/* ************************************************************************ */
/*                                                                          */
/*                          End display functions.                          */
/*                                                                          */
/* ************************************************************************ */

/* ************************************************************************ */
/*                                                                          */
/*                          End display functions.                          */
/*                                                                          */
/* ************************************************************************ */

/* ************************************************************************ */
/*                                                                          */
/*                          End display functions.                          */
/*                                                                          */
/* ************************************************************************ */

/* ************************************************************************ */
/*                                                                          */
/*                               Begin logic.                               */
/*                                                                          */
/* ************************************************************************ */

/* ************************************************************************ */
/*                                                                          */
/*                              Begin logic.                                */
/*                                                                          */
/* ************************************************************************ */

// Schedules are:
//      runDailyStartSchedule
//      runDailyStopSchedule
//      runIncrementalSchedule
//      processDates (annual)
def getAppType(){
    return 'schedule'
}

def installed() {
    app.updateLabel(parent.appendChildAppTitle(app.getLabel(), 'Schedule'))
    updated()
}

// In updated, if schedule should be active, runDailyStartSchedule (and let it reset everything)
// In updated, if not schedule active, reset vars, clear schedules (including dates) and run setStartSchedule + setStopSchedule
// setTime does not need to be reset
def updated() {
    putLog(new Exception(),'info','^ Updated ^')
    thisAppType = getAppType()
    app.updateLabel(parent.appendChildAppTitle(app.getLabel(), 'Schedule'))

    parent.updateChildAppDevices(settings['outputDevice'], app.id)
    subscribeDevices()

    unschedule('runDailyStartSchedule')
    unschedule('runDailyStopSchedule')
    unschedule('runIncrementalSchedule')
    unschedule('processDates')      // In case dates were removed tho there'd be no harm in leaving it
    
    parent.clearTableByAppId('schedule', app.id, app.label)    // Don't use clearScheduleDevicesFromTable, becuase the selected devices may have changed

    setEnvironmentActive()
    processDates()
    setScheduleTime()       // Need this before using ttime

    if(ttime['start']['time'] != null && ttime['stop']['time'] != null && parent.checkNowBetweenTimes(ttime['start']['time'], ttime['stop']['time'], app.label)) {
        putLog(new Exception(), 'debug', 'Schedule is current; running schedule start.')
        runDailyStartSchedule()
        return
    } else {
        setStartSchedule()
    }
    setStopSchedule()

    putLog(new Exception(),'info','¬ Updated ¬')
}

def uninstalled(){
    unschedule()
    parent.clearTableByAppId(getAppType(), app.id, app.label)
    parent.updateChildAppDevices([], app.id)
}
// If atomicState.start is in the past, then run runDailyStartSchedule (and let it reset everything)
// If atomicState.start is not in the past, and schedule is active, just resume incremental
// If atomicState.start is not in the past, and schedule is not active, reset vars, and run setStartSchedule + setStopSchedule (just to clean slate it)
// Do not need to rest ttime[][time] except with updated
def initialize() {
    putLog(new Exception(),'info','^ Initialize ^')
    thisAppType = getAppType()

    // Performed start, and schedule is still active
    if(atomicState.continuous) {
        // run incremental
        runIncrementalSchedule()
        return
    }

    // We missed the start but not the end but not continuous; trigger the start and hope for the best
    if(atomicState.startDateTime && atomicState.stopDateTime && atomicState.startDateTime < now() && atomicState.stopDateTime > now()){     
        runDailyStartSchedule()
        return
    }

    // Other options: no stop time, or we missed the entire schedule run
    setScheduleTime()
    setStartSchedule()
    setStopSchedule()
    
    putLog(new Exception(),'info','¬ Initialize ¬')
}
def resumeSchedule(singleDevice){
    if(!getEnvironmentActive()) return
    thisAppType = getAppType()
    getScheduleTime()
    // Bring an incremental schedule up to date, since it may not have run while devices were off
    if(continuous && parent.checkNowBetweenTimes(ttime['start']['time'], ttime['stop']['time'], app.label)) {
        def incrementalMap = buildAllLevelMaps('incremental', getPercentComplete())
        if(incrementalMap) parent.mergeMapToTableSingle(singleDevice, 'incremental', incrementalMap, app.label)
    }
    parent.applyScheduleLevels(singleDevice, app.id, app.label)
}

def getPercentComplete(){
    def elapsedMillis = parent.getTimeOfDayInMillis(now(), app.label) - ttime['start']['time']
    if(elapsedMillis < 0) elapsedMillis += parent.CONSTDayInMilli()
    def percentComplete = (elapsedMillis / ttime['total'])
    if(percentComplete > 1) percentComplete = 1
    return percentComplete
}

def handleStateChange(event){
    thisAppType = getAppType()
    if(event.value != 'on' && event.value != 'off') return 
    if(!checkOwnEvent(event, 'state', event.value)) parent.updateTableCapturedState(event.device, event.value, thisAppType, app.id, app.label)
    // Resume the schedule however the device was turned on
    if(event.value == 'on') resumeSchedule(event.device)
}

def handleBrightnessChange(event){
    // Fans report both "level" and "speed"; only "speed" is used for them
    if(event.name == 'level' && parent.checkIsFan(event.device, app.label)) return
    def newLevel = event.value
    if(event.name == 'level') newLevel = newLevel.toBigDecimal().intValue()
    captureLevel(event, 'brightness', newLevel)
}

def handleColorTemperatureChange(event){
    if(event.device.currentValue('colorMode') == 'RGB') return
    captureLevel(event, 'colorTemperature', event.value.toBigDecimal().intValue())
}

def handleHueChange(event){
    if(event.device.currentValue('colorMode') != 'RGB') return
    def newLevel = event.value.toBigDecimal().intValue()
    if(newLevel == 0) newLevel = 1
    captureLevel(event, 'hue', parent.convertHueValueFromDefault(newLevel, app.label))
}

def handleSatChange(event){
    if(event.device.currentValue('colorMode') != 'RGB') return
    def newLevel = event.value.toBigDecimal().intValue()
    if(newLevel == 0) newLevel = 1
    captureLevel(event, 'saturation', newLevel)
}

def captureLevel(event, levelType, newLevel){
    thisAppType = getAppType()
    if(checkOwnEvent(event, levelType, newLevel)) return
    parent.updateTableCapturedLevel(event.device, levelType, newLevel, app.label)
}

def checkOwnEvent(event, levelType, eventValue){
    if(event.type == 'physical') return false      // Someone operated the device itself
    return parent.checkPriorEvent(event.device.id, levelType, eventValue, app.id, app.label)
}

def setLastActionTime(){
    atomicState.'lastActionTime' = now()
}

// Creates the schedule for start and stop
def setStartSchedule(){
    if(!ttime['start']['dateTime']) return
    timeMillis = ttime['start']['dateTime'] - now()
    if(timeMillis < 0) timeMillis += parent.CONSTDayInMilli() + 1500   // Add seconds to allow stop schedule(s) to run; not sure about this
    setScheduleEvent(timeMillis, '', 'runDailyStartSchedule', '', true)
    putLog(new Exception(), 'trace', 'Scheduling start to run in ' + getTimeText(timeMillis) + '.')
    
    return true
}

def setStopSchedule(){
    if(!ttime['stop']['dateTime']) return
    
    timeMillis = ttime['stop']['dateTime'] - now()
    if(timeMillis < 0) timeMillis += parent.CONSTDayInMilli()
    setScheduleEvent(timeMillis, '', 'runDailyStopSchedule', '', true)
    putLog(new Exception(), 'trace', 'Scheduling stop to run in ' + getTimeText(timeMillis) + '.')

    return true
}

// Performs actual changes at time set with startAction
// Called only by schedule set in incrementalSchedule
def runDailyStartSchedule(){
    putLog(new Exception(), 'info', '^ runDailyStartSchedule ^')
    thisAppType = getAppType()
    atomicState.remove('incrementalRuns')
    atomicState.remove('incrementalChanges')
    atomicState.lastStartMillis = now()

    setScheduleTime()
    setStartSchedule()        // Reschedule
    setStopSchedule()    // Need to do this for first time it runs (could be in initialize instead)

    if(settings['stopTimeType'] && settings['stopTimeType'] != 'none') setScheduleTime()
    if(continuous) {
        setScheduleEvent(baseFrequency, '', 'runIncrementalSchedule', '', true)
        putLog(new Exception(), 'trace', 'Initiating incremental schedule in ' + getTimeText(baseFrequency) + '.')
        atomicState.lastIncrementalActive = true
    }

    if(!getEnvironmentActive()) {
        putLog(new Exception(), 'trace', 'Schedule environment is inactive; suspending schedule.')
        if(ttime['stop']['time']) atomicState.activeAtStart = false
        if(continuous) {
            atomicState.lastIncrementalActive = false
            // Changes made before the schedule started are not overrides
            def startMap = buildAllLevelMaps('start')
            settings['outputDevice'].each{singleDevice-> clearNonScheduleFromTable(singleDevice.id, startMap) }
        }
        return
    }
    if(ttime['stop']['time']) atomicState.activeAtStart = true
    
    if(settings['startMode']) parent.changeMode(settings['startMode'], app.label)
    
    if(!settings['outputDevice']) {     // Exit if just doing mode
        setLastActionTime()
        return
    }

    def stateLogMessage = ''
    def scheduleMap = buildAllLevelMaps('start')
    parent.mergeMapToTableMulti(settings['outputDevice'], thisAppType, scheduleMap, app.label)
    def changes = []
    settings['outputDevice'].each{singleDevice->
        clearNonScheduleFromTable(singleDevice.id, scheduleMap) // clear out any "manual overrides"
        def stateValue = performToggle(singleDevice, settings['startAction'])
        changes << [device: singleDevice, state: stateValue, levels: scheduleMap]
    }
    setLastActionTime()
    parent.setDevicesMulti(changes, thisAppType, app.id, true, app.label)

    if(!ttime['stop']['time']) {
        atomicState.remove('startTime')
        atomicState.remove('startDateTime')
        clearScheduleDevicesFromTable()
    }
    if(scheduleMap || stateLogMessage) logMessage = 'Schedule start setting device actions ' + stateLogMessage + ' and applying these settings: ' + scheduleMap
    if(!scheduleMap && !stateLogMessage) logMessage = 'Schedule start not doing anything'
    if(ttime['stop']['time']) logMessage += '. Stopping in ' + getTimeText(ttime['total']) + '.'
    if(logMessage) putLog(new Exception(), 'trace', logMessage)
    putLog(new Exception(), 'info', '¬ runDailyStartSchedule ¬')
}

// Performs actual changes at time set with startAction
// Called only by schedule set in incrementalSchedule
def runDailyStopSchedule(){
    putLog(new Exception(), 'info', '^ runDailyStopSchedule')
    unschedule('runIncrementalSchedule')
    thisAppType = getAppType()
    setScheduleTime()
    setStopSchedule()
    
    if(!atomicState.activeAtStart) {
        putLog(new Exception(), 'trace', 'Inactive at start; skipping stop actions.')
        return
    }

    if(settings['stopMode']) parent.changeMode(settings['stopMode'], app.label)
    
    if(!settings['outputDevice']) {
        setLastActionTime()
        putLog(new Exception(), 'info', '¬ runDailyStopSchedule ¬')
        return
    }

    def logMessage = ''
    def scheduleMap = buildAllLevelMaps('stop')
    def changes = []
    settings['outputDevice'].each{singleDevice->
        // Leave a device alone if it was turned off from outside during the schedule
        if(parent.checkTurnedOffExternally(singleDevice, atomicState.lastStartMillis)) return
        // Stop levels are not applied to attributes changed outside of the schedule
        def deviceMap = parent.removeOverriddenLevels(singleDevice.id, scheduleMap, app.label)
        parent.mergeMapToTableSingle(singleDevice, thisAppType, deviceMap, app.label)
        def stateValue = performToggle(singleDevice, settings['stopAction'])
        changes << [device: singleDevice, state: stateValue, levels: deviceMap]

        if(stateValue) {
            if(logMessage) logMessage += ', '
            logMessage += '[' + singleDevice + '] ' + stateValue
        }
    }
    setLastActionTime()
    parent.setDevicesMulti(changes, thisAppType, app.id, true, app.label)
    if(scheduleMap || logMessage) logMessage = 'Schedule stop setting device actions ' + logMessage + ' and applying these settings: ' + scheduleMap
    if(!scheduleMap && !logMessage) logMessage = 'Schedule stop not doing anything.'
    if(getLogLevel() == 5 && continuous){
        logMessage += ' Incremental ran ' +  atomicState.incrementalRuns + ' times, and applied changes ' + atomicState.incrementalChanges + ' times.'
        atomicState.remove('incrementalRuns')
        atomicState.remove('incrementalChanges')
    }
    clearSchedule(true)        // Clear schedule from master table
    if(logMessage) putLog(new Exception(), 'trace', logMessage)
    putLog(new Exception(), 'info', '¬ runDailyStopSchedule ¬')
}

// Is unscheduled from runDailyStopSchedule
def runIncrementalSchedule(){
    putLog(new Exception(), 'debug', '^ runIncrementalSchedule')
    thisAppType = getAppType()
        
    getScheduleTime()
    
    if(getLogLevel() == 5) atomicState.incrementalRuns++
        
    if(!settings['outputDevice']) return
    if(!ttime['stop']['dateTime']) return
    if(!continuous) return

    def anyOn = parent.checkAnyOnMulti(settings['outputDevice'], app.label)
    def activeEnvironment = getEnvironmentActive()
    if(!activeEnvironment || !anyOn) {
        minimumFrequency = parent.CONSTScheduleMinimumInactiveFrequencyMilli()
        setScheduleEvent(minimumFrequency, '', 'runIncrementalSchedule', '', true)        // Reschedule (if not active)
        if(lastIncrementalActive) {
            atomicState.lastIncrementalActive = false
        }
        if(!activeEnvironment) putLog(new Exception(), 'debug', 'Schedule environment is not active, rescheduling incremental for ' + getTimeText(minimumFrequency) + '.')
        if(!anyOn) putLog(new Exception(), 'debug', 'No devices are on, rescheduling incremental for ' + getTimeText(minimumFrequency) + '.')
        return
    }
    
    setScheduleEvent(baseFrequency, '', 'runIncrementalSchedule', '', true)        // Reschedule
    
    if(!lastIncrementalActive) atomicState.lastIncrementalActive = true
    incrementalUpdate = false       // Tracks if any changes occured in this increment

    def percentComplete = getPercentComplete()
    def elapsedMillis = Math.round(percentComplete * ttime['total'])

    def incrementalMap = buildAllLevelMaps('incremental', percentComplete)
    parent.mergeMapToTableMulti(settings['outputDevice'], 'incremental', incrementalMap, app.label)
    
    setLastActionTime()
    if(incrementalMap) {
        def changes = settings['outputDevice'].collect{singleDevice->
            [device: singleDevice, levels: parent.removeOverriddenLevels(singleDevice.id, incrementalMap, app.label)]
        }
        parent.setDevicesMulti(changes, thisAppType, app.id, false, app.label)
    }

    if(getLogLevel() == 5) {
        if(incrementalMap) atomicState.incrementalChanges++
        if(incrementalMap) logMessage = 'Incremental schedule applying these settings ' + incrementalMap + ' to these devices ' + settings['outputDevice']
        if(!incrementalMap) logMessage = 'No incremental changes (' + settings['outputDevice'] + '.'
        putLog(new Exception(), 'debug', logMessage + ' Schedule has been running for ' + getTimeText(elapsedMillis) + ', and is ' + Math.round(percentComplete * 10000) / 100 + '% complete (' + getTimeText(ttime['total'] - elapsedMillis) + ' left). Rescheduling incremental for ' + getTimeText(baseFrequency) + '.')
    }
    putLog(new Exception(), 'debug', '¬ runIncrementalSchedule ¬')
}

def buildAllLevelMaps(startType, percentComplete = null){
    def brightnessMap = getLevelMap(startType, 'brightness', percentComplete)
    def hueMap = getLevelMap(startType, 'hue', percentComplete)
    def saturationMap = getLevelMap(startType, 'saturation', percentComplete)
    def colorTemperatureMap = null
    if(startType != 'incremental') colorTemperatureMap = getLevelMap(startType, 'colorTemperature', percentComplete)
    if(startType == 'incremental' && (!hueMap || !saturationMap)) colorTemperatureMap = getLevelMap(startType, 'colorTemperature', percentComplete)
    return parent.combineMaps(brightnessMap, colorTemperatureMap, hueMap, saturationMap, '', app.label)
}
def getLevelMap(startType, levelType, percentComplete){
    if(startType == 'incremental') level = getIncrementalLevelSingle(levelType, percentComplete)
    if(startType != 'incremental') level = settings[startType + levelType.capitalize() + 'Level']
    if(!level) return
    return [(levelType):[currentLevel:level, appId:app.id]] 
}

// levelType expects 'brightness', 'colorTemperature', 'hue', 'saturation'
// With Hue, checks reverse
def getIncrementalLevelSingle(levelType, percentComplete){
    if(!levelType) return
    if(!percentComplete) return
    
    startLevel = settings['start' + levelType.capitalize() + 'Level']
    stopLevel = settings['stop' + levelType.capitalize() + 'Level']
    
    if(!startLevel) return
    if(!stopLevel) return

    forward = false
    if(startLevel < stopLevel) forward = true
    
    if(levelType == 'hue' && settings['hueDirection'] == 'reverse') forward = false
    if(levelType == 'hue' && settings['hueDirection'] == 'forward') forward = true

    //forward or reverse, except hue going past 360
    totalRange = Math.abs(startLevel - stopLevel)
    
    if(levelType == 'hue'){
        if(settings['hueDirection'] == 'reverse' && startLevel > stopLevel) totalRange = startLevel - stopLevel
        if(settings['hueDirection'] == 'forward' && startLevel > stopLevel) totalRange = (360 - startLevel) + stopLevel
        if(settings['hueDirection'] == 'reverse' && startLevel < stopLevel) totalRange = startLevel + (360 - stopLevel)
    }
    
    if(forward) resultLevel = Math.round(totalRange * percentComplete + startLevel)
    if(!forward) resultLevel = Math.round(startLevel - totalRange * percentComplete)
    if(resultLevel == 0) resultLevel = 1
    if(levelType == 'hue'){
        if(resultLevel < 1) resultLevel += 360
        if(resultLevel > 360) resultLevel = resultLevel - 360
    }
    
    return resultLevel
}

def subscribeDevices(){
    unsubscribe()
    subscribe(settings['outputDevice'], 'switch', handleStateChange)
    subscribe(settings['outputDevice'], 'hue', handleHueChange)
    subscribe(settings['outputDevice'], 'saturation', handleSatChange)
    subscribe(settings['outputDevice'], 'colorTemperature', handleColorTemperatureChange)
    subscribe(settings['outputDevice'], 'level', handleBrightnessChange)
    subscribe(settings['outputDevice'], 'speed', handleBrightnessChange)
    subscribe(location, 'mode', setEnvironmentActive)
    subscribe(settings['ifPersonHome'], 'presence', setEnvironmentActive)
    subscribe(settings['ifPersonNotHome'], 'presence', setEnvironmentActive)
    //subscribe(location, 'systemStart', handleSystemBoot)
    //subscribe(location, 'timeZone', handleTimezone)
    return
}

// Change this to resetting everything?
def clearSchedule(uninstall = false){
// Is called from incremental, so do not call unschedule (which would clear start/stop schedules)
    atomicState.remove('startTime')        // Clear out schedule times (can changed with sunrise/sunset)
    atomicState.remove('stopTime')
    atomicState.remove('stopDateTime')
    atomicState.remove('totalTime')
    atomicState.remove('baseFrequency')
    atomicState.remove('activeAtStart')
    atomicState.remove('incrementalRuns')
    atomicState.remove('incrementalChanges')
    atomicState.remove('continuous')
    atomicState.remove('lastIncrementalActive')
    clearScheduleDevicesFromTable(uninstall)
}

// Called from Incremental, so do not use ttime

def clearScheduleDevicesFromTable(uninstall = false){                        // Called from schedule start and stop, or else devices won't have changed
    // Time check prevents lights returning to default settings (and flickering)
    if(!uninstall && continuous) return
    putLog(new Exception(), 'debug', 'Removing scheduled settings from master device table.')
    settings['outputDevice'].each{singleDevice->
        parent.clearTableByDeviceAndAppId(singleDevice.id, thisAppType, app.id, app.label)
    }
}

def clearNonScheduleFromTable(singleDeviceId, settingsMap){
    // Only clear settings relevant to this schedule
    if(settingsMap?.'brightness') parent.clearTableByDeviceAndType(singleDeviceId, 'nonSchedule', 'brightness', app.label)
    if(settingsMap?.'colorTemperature' && !settingsMap?.'hue' && !settingsMap?.'saturation') parent.clearTableByDeviceAndType(singleDeviceId, 'nonSchedule', 'colorTemperature', app.label)
    if(settingsMap?.'hue') parent.clearTableByDeviceAndType(singleDeviceId, 'nonSchedule', 'hue', app.label)
    if(settingsMap?.'saturation') parent.clearTableByDeviceAndType(singleDeviceId, 'nonSchedule', 'saturation', app.label)
}

/* ************************************************************************ */
/*                                                                          */
/*                               End logic.                                 */
/*                                                                          */
/* ************************************************************************ */

/* ************************************************************************ */
/*                                                                          */
/*                               End logic.                                 */
/*                                                                          */
/* ************************************************************************ */

/* ************************************************************************ */
/*                                                                          */
/*                               End logic.                                 */
/*                                                                          */
/* ************************************************************************ */

/* ************************************************************************ */
/*                                                                          */
/*                         Begin common functions.                          */
/*                                                                          */
/* ************************************************************************ */

/* ************************************************************************ */
/*                                                                          */
/*                         Begin common functions.                          */
/*                                                                          */
/* ************************************************************************ */
// Copy/paste between all child apps

// Not used by schedule or sensor (yet)
// Needs to be moved back into non-shared
def buildActionMap(thisAppType){
    thisAppType = getAppType()
    if(thisAppType == 'sensor') return

    return [['action':'on', 'actionText':'turn on', 'descriptionActive':'Turns on', 'description': 'Turn on', 'type':'on', 'defaultButton':1, 'advanced':false],
        ['action':'off', 'actionText':'turn off', 'descriptionActive':'Turns off', 'description': 'Turn off', 'type':'on', 'defaultButton':5, 'advanced':false],
        ['action':'brighten', 'actionText':'brighten', 'descriptionActive':'Brightens', 'description': 'Brighten', 'type':'dim', 'defaultButton':2, 'advanced':false],
        ['action':'dim', 'actionText':'dim', 'descriptionActive':'Dims', 'description': 'Dim', 'type':'dim', 'defaultButton':4, 'advanced':false],
        ['action':'toggle', 'actionText':'toggle', 'descriptionActive':'Toggles', 'description': 'Toggle', 'type':'other', 'defaultButton':3, 'advanced':false],
        ['action':'resume', 'actionText':'resume schedule', 'descriptionActive':'Resumes schedule (if none, turn off)', 'description': 'Resume schedule (if none, turn off)', 'type':'other', 'advanced':true],
        ['action':'brightness', 'actionText':'set brightness', 'descriptionActive':'Sets brightness', 'description': 'Set brightness', 'type':'other', 'advanced':true],
        ['action':'colorTemperature', 'actionText':'set color temperature', 'descriptionActive':'Sets color temperature', 'description': 'Set color temperature', 'type':'other', 'advanced':true],
        ['action':'color', 'actionText':'set color', 'descriptionActive':'Sets color', 'description': 'Set color', 'type':'other', 'advanced':true],
        ['action':'cycleColor', 'actionText':'cycle through colors', 'descriptionActive':'Cycles through colors', 'description': 'Cycle through colors', 'type':'other', 'advanced':true]]
}
                                    
def setUILinks(){
    infoIcon = '<img src="http://emily-john.love/icons/information.png" width=20 height=20>'
    errorIcon = '<img src="http://emily-john.love/icons/error.png" width=20 height=20>'
    warningIcon = '<img src="http://emily-john.love/icons/warning.png" width=20 height=20>'
    filterYesIcon = '<img src="http://emily-john.love/icons/filterEnable.png" width=20 height=20>'
    filterNoIcon = '<img src="http://emily-john.love/icons/filterDisable.png" width=20 height=20>'
    filterLightIcon = '<img src="http://emily-john.love/icons/light.png" width=20 height=20>'
    filterColorIcon = '<img src="http://emily-john.love/icons/color.png" width=20 height=20>'
    filterSwitchIcon = '<img src="http://emily-john.love/icons/switch.png" width=20 height=20>'
    filterMergeIcon = '<img src="http://emily-john.love/icons/merge.png" width=20 height=20>'
    filterNoMergeIcon = '<img src="http://emily-john.love/icons/noMerge.png" width=20 height=20>'
    moreOptions = ' (click for more options)'
    expandText = ' (Click to expand/collapse)'
}

// messageText can be string or list
// If list, produces separate messages
def displayOutputMessages(messageType, messageText, width = 12, hideIcon = false){
    if(!messageType) return
    if(messageText instanceof List) { messageText.removeAll { !it } }
    if(!messageText) return
    if(!width) width = 12
    def divStyle = ''
    def icon = ''
    if(messageType == 'info') {
        divStyle = 'background-color:AliceBlue'
        icon = infoIcon
    }
    if(messageType == 'warning') {
        divStyle = 'background-color:LemonChiffon'
        icon = warningIcon
    }
    if(messageType == 'error') {
        divStyle = 'background-color:Bisque'
        icon = errorIcon
    }
    if(messageType == 'highlight') divStyle = 'background-color:Wheat'
    if(messageType == 'label') divStyle = 'background-color:#DCDCDC'
    
    if(hideIcon) icon = ''
    def messagePrefix = '<div style="' + divStyle + '">' + icon + ' '
    def messageSuffix = '</div>'
    if(messageText instanceof List) messageText = messageText.join(messageSuffix + messagePrefix)		// Joins list items with '</div><div>'
    
    if(messageType == 'highlight') return messagePrefix + messageText + messageSuffix
    return paragraph(messagePrefix + messageText + messageSuffix, width:width)
}

def addFieldName(fieldTitle, fieldName){
    if(!fieldName) return fieldTitle
    if(getLogLevel() != 6) return fieldTitle
    return fieldTitle + ' [' + fieldName + ']'
}

def getTimeText(timeMillis){
    if(!timeMillis) return ''
    if(timeMillis < 3000) return timeMillis.toString() + ' milliseconds'		// Less than 3 seconds, use millis
    if(timeMillis < 180000) return Math.round(timeMillis / 1000).toString() + ' seconds'	// Less than 3 minutes, use seconds
    if(timeMillis < 10800000) return Math.round(timeMillis / 60000).toString() + ' minutes'	// Less than 3 hours, use minutes
    return Math.round(timeMillis / 3600000).toString() + ' hours'	// Less than 3 hours, use minutes
}

// Begin Name

def displayNameOption(){
    def complete = true
    if(!app.label) complete = false
    
    fieldTitle = thisAppType.capitalize() + ' name:'
    if(complete == 'incomplete') fieldTitle = 'Set name for this ' + thisAppType + ' setup:'
    
    def labelWidth = 0
    def fieldWidth = 12
    if(complete) labelWidth = 2
    if(complete) fieldWidth = 12 - labelWidth
    displayOutputMessages('label', fieldTitle, labelWidth)
    
    label title: '', required: false, width: fieldWidth, submitOnChange:true
    
    if(!complete) displayOutputMessages('info', 'Name this ' + thisAppType + ' setup. Each ' + thisAppType + ' setup must have a unique name.')
}

// End Name
// Begin Advanced

def displayAdvancedOption(){
    if(!app.label) return
    if(thisAppType != 'schedule' && !settings['inputDevice']) return
    if(thisAppType in ['pico', 'cube'] && !settings['customActionsSetup']) return
    if(thisAppType == 'schedule'){
        if(!ttime['start']['valid']) return
        if(!ttime['stop']['valid']) return
    }
    if(anyErrors) return
    
    fieldName = 'advancedSetup'
    def complete = true
    //if(!settings[fieldName]) complete = false

    def fieldTitle = ['Showing advanced setup.', '']
    if(complete) fieldTitle = ['Keeping it simple.', 'Click to show advanced setup.']
    
    displayBoolField(fieldName, fieldTitle[0], fieldTitle[1], false)
}

// End Advanced
// Begin Input Device

def displayInputDeviceOption(){
    if(!app.label) return
    if(thisAppType == 'schedule') return
    if(thisAppType == 'sensor' && !sensorMapEntry) return
    
    def fieldName = 'inputDevice'
    def complete = true
    if(!settings[fieldName]) complete = false

    fieldTitle = getInputDeviceOptionTitle(fieldName, complete)
    
    def messageText = ''
    if(thisAppType == 'pico') messageText = 'Select which Lutron Caseta(s) and/or Pico(s) to setup. You can select multiple devices, but all should have the same number of buttons, and they will all do the same thing(s).'
    if(thisAppType == 'cube') messageText = 'Select which Lutron Caseta(s) and/or Pico(s) to setup, but they will all do the same thing(s).'
    if(!complete) displayOutputMessages('info', messageText)
    
    def fieldOptions = getInputDeviceFieldOptions(fieldName)
    if(fieldOptions) fieldName += 'Id'
    
    capability = 'capability.pushableButton'
    if(thisAppType == 'sensor') capability = 'capability.' + sensorMapEntry.'capability'
    if(fieldOptions) displaySelectField(fieldName, fieldTitle, fieldOptions, true, true, 'inputDeviceFilter')
    if(!fieldOptions) displayDeviceSelectField(fieldName, fieldTitle, capability, true, 'inputDeviceFilter')
    
    displayOutputMessages('info',  'If you don\'t see the device you want, make sure you have it selected in the Master app.')
}
def getInputDeviceOptionTitle(fieldName, complete){
    if(thisAppType == 'sensor'){
        fieldTitle = 'Select sensor(s) to setup:'
        if(complete){
            fieldTitle = 'Sensor:'
            if(settings[fieldName].size() > 1) fieldTitle = 'Sensors:'
        }
    }
    if(thisAppType == 'pico'){
        fieldTitle = 'Select button device(s) to setup:'
        if(complete){
            fieldTitle = 'Pico:'
            if(settings[fieldName].size() > 1) fieldTitle = 'Pico controllers:'
        }
    }
    if(thisAppType == 'cube'){
        fieldTitle = 'Select MagicCube(s) to setup:'
        if(complete){
            fieldTitle = 'MagicCube:'
            if(settings[fieldName].size() > 1) fieldTitle = 'MagicCubes:'
        }
    }
    return fieldTitle
}
def getInputDeviceFieldOptions(fieldName){
    def fieldOptions = ''
    resetInputDevices(fieldName)
    if(state['inputDeviceFilterValue'] == null) state['inputDeviceFilterValue'] = true
    useFilteredinputDeviceList = false
    if(state['inputDeviceFilterValue'] && (inputDeviceOptions || parent.getDeviceList())) useFilteredinputDeviceList = true
    if(useFilteredinputDeviceList) resetInputDevices(fieldName)
    if(!useFilteredinputDeviceList) syncInputDeviceIds(fieldName)
    if(useFilteredinputDeviceList){
        fieldOptions = inputDeviceOptions
        if(parent.getDeviceList() && !fieldOptions) return
    }
    if(fieldOptions) {
        fieldName += 'Id'
        newValue = []
        if(fieldOptions.size() == 1) {
            app.updateSetting(fieldName, [type: 'enum', value: fieldOptions.keySet()])
            return
        }
    }
    return fieldOptions
}
def syncInputDeviceIds(deviceName){
    if(!deviceName) return
    idName = deviceName + 'Id'
    if(!settings[deviceName]){
        if(settings[idName]) app.removeSetting(idName)
        return
    }
    deviceIds = settings[deviceName].collect{it.id}
    def currentIds = settings[idName]
    if(!currentIds) currentIds = []
    if(deviceIds.toSet() != currentIds.toSet()) app.updateSetting(idName, [type: 'enum', value: deviceIds])
}
// Only used by sensor
def resetInputDevices(deviceName){
    if(thisAppType != 'sensor') return
    if(!deviceName) return
    setInputDeviceById(deviceName + 'Id', deviceName, sensorMapEntry.'capability')
}
// Only used by sensor
def setInputDeviceById(deviceIdName, deviceName, capability){
    app.removeSetting(deviceName)
    if(!settings[deviceIdName]) return
    if(!(parentDeviceList = parent.getDeviceList())) return
    newVar = []
    settings[deviceIdName].each{deviceId->
        foundDevice = parentDeviceList.find{it.id == deviceId}
        // Not in the Master app's list: keep the device already selected here (so its name stays available)
        if(!foundDevice) foundDevice = settings[deviceName]?.find{it.id == deviceId}
        if(foundDevice) newVar.add(foundDevice)
    }
    if(newVar) app.updateSetting(deviceName, [type: 'capability.' + capability, value: newVar])
}
def inputDeviceOptionProcessParentDeviceList(capability){
    if(!allDeviceOptions) return
    if(!capability) return
    inputDeviceList = [:]
    //fullList = [:]
    allDeviceOptions.each{singleDevice->
        if(singleDevice.hasCapability(capability.capitalize())){
            inputDeviceMatch = inputDeviceOptionProcessParentDeviceListMatch(singleDevice)
            if(inputDeviceMatch) inputDeviceList.put([singleDevice.id, getDeviceName(singleDevice)])    // This confirmed works
            //if(!inputDeviceMatch) fullList.put([singleDevice.'id', getDeviceName(singleDevice)])
        }
    }
    if(settings['inputDeviceId']){
        settings['inputDeviceId'].each{inputDeviceIdValue->
            if(!inputDeviceList.containsKey(inputDeviceIdValue)){
                // Not in the Master app's list, so the name comes from the device already selected here
                missingDevice = settings['inputDevice']?.find{it.id == inputDeviceIdValue}
                missingDeviceName = inputDeviceIdValue
                if(missingDevice) missingDeviceName = getDeviceName(missingDevice)

                inputDeviceList.put([inputDeviceIdValue, missingDeviceName + ' (not selected in Master app)'])
            }
        }
    }
    if(!inputDeviceList) return
    return inputDeviceList.sort{it.value.toLowerCase()}
}

// End Input Device
// Begin Output Device

def displayOutputDeviceOption(){
    if(thisAppType != 'schedule' && !inputDevice) return
    if(anyErrors) return
    
    def fieldName = 'outputDevice'
    def complete = true
    if(!settings[fieldName]) complete = false

    def fieldTitle = 'Select all device(s) to control with the ' + thisAppType + ':'
    if(!complete){
        if(thisAppType != 'sensor') fieldTitle = 'Select all device(s) to control with the ' + thisAppType + ':'
        if(thisAppType == 'sensor') fieldTitle = 'Select all device(s) to control with the sensor:'
        if(thisAppType == 'sensor' && settings['inputDevice'].size() > 1) fieldTitle = 'Select all device(s) to control with the sensors:'
    }

    def messageText = getDeviceOverlapMessage()
    if(thisAppType == 'sensor' && sensorMapEntry.'type' == 'bool') messageText = 'Note the sensor routine starts with "' + sensorMapEntry.'start' + '" and stops with "' + sensorMapEntry.'stop' + '". It will only run if the prior instance has stopped.'

    capabilitiesType = 'switch'
    if(state['outputDeviceFilterValue'] == 1) capabilitiesType = 'switchLevel'
    if(state['outputDeviceFilterValue'] == 2) capabilitiesType = 'colorMode'
                                                                                                                        
    displayDeviceSelectField(fieldName, fieldTitle, 'capability.' + capabilitiesType, true, 'outputDeviceFilter')
    displayOutputMessages('info', messageText)
    
}
def getDeviceOverlapMessage(){
    if(!getParent()) return
    if(thisApppType != 'schedule') return
    if(!settings['outputDevice']) return
    def scheduleNames = parent.getOutputDeviceOtherChildAppNames(settings['outputDevice'], thisAppType, app.id)
    if(!scheduleNames) return
    
    def messages = settings['outputDevice'].findAll{ scheduleNames[it.id.toString()] }.collect{ singleDevice->
        def deviceName = 'This device'
        if(settings['outputDevice'].size() > 1) deviceName = '<a href="/device/edit/' + singleDevice.id.toString() + '" target="_blank"><font color="#0000AA">' + getDeviceName(singleDevice) + '</font></a>'
        def names = scheduleNames[singleDevice.id.toString()].collect{ '<a href="/installedapp/configure/' + it.appId + '/setup" target="_blank"><font color="#115588">' + it.name + '</font></a>' }
        def nameList = names[0]
        if(names.size() > 1) nameList = names[0..-2].join(', ') + ', and ' + names[-1]
        return deviceName + ' is also controlled by: ' + nameList + '.'
    }
    return messages
}

// End Output Device
// Begin Schedule section

def displayScheduleSection(){
    if(thisAppType != 'schedule' && !inputDevice) return        // schedule has no input device
    if(!settings['outputDevice']) return
    if(thisAppType in ['pico','cube'] && !checkAnyDeviceSet()) return
    if(thisAppType != 'schedule' && !settings['advancedSetup'] && !ttime['start']['time'] && !ttime['stop']['time']) return

    def fieldName = 'schedule'
    def complete = true
    if(!settings['startTimeType'] || !settings['stopTimeType']) complete = false

    def hidden = true
    if(!complete) hidden = false
    if(!ttime['start']['valid']) hidden = false
    if(!ttime['stop']['valid']) hidden = false
    if(thisAppType != 'schedule' && settings['startTime'] && settings['startTime'] == settings['stopTime']) hidden = false
    
    def errorText = ''
    def messageText = []
    if(thisAppType != 'schedule' && settings['startTime'] && settings['startTime'] == settings['stopTime']) errorText = 'You can\'t have the same time to start and stop.'
    if(ttime['start']['dateTime'] && ttime['stop']['dateTime']) messageTimeText = getTimeText(ttime['stop']['dateTime'] - ttime['start']['dateTime'])
    def messages = ['This will limit when this ' + thisAppType + ' is active. You can create another ' + thisAppType + ' "app" to do something else for opposite times/days.',
                    'Stop time is before start time, which is perfectly fine, but stop time will be assumed to be the next day (i.e. the duration is approximately ' + messageTimeText + ').',
                    'Every schedule that starts will stop, even if the stop day falls on a day not permitted. For instance, if scheduled for only Mondays and the stop time falls on the next day, stop actions/levels will still be set.',
                    'You can\'t have the same time to start and stop.']
    if(thisAppType != 'schedule' && !settings['startTimeType'] && ttime['start']['valid'] && ttime['stop']['valid'] && 
    !settings['days']  && !settings['includeDates'] && !settings['excludeDates']) messageText += (messages[0])
    if(thisAppType == 'schedule'){
        if(ttime['start']['time'] && ttime['stop']['time'] && ttime['start']['time'] > ttime['stop']['time']) messageText += (messages[1])
        if(settings['days'] || settings['includeDates'] || settings['excludeDates']) messageText += (messages[2])
    }
    
    if(thisAppType != 'schedule') section(){}
    sectionTitle = [getTimeSectionTitle(fieldName,'start'),getTimeSectionTitle(fieldName,'stop')].join('<br>')

    section(hideable: true, hidden: hidden, sectionTitle){
        displayOutputMessages('error', errorText)
        displayOutputMessages('info', messageText)

        displayTimeTypeOption('start')
        displayTimeOption('start')
        displaySunriseTypeOption('start')
        displaySunriseOffsetOption('start')
        displayTimeTypeOption('stop')
        displayTimeOption('stop')
        displaySunriseTypeOption('stop')
        displaySunriseOffsetOption('stop')
    }
    displayDaysAndDatesSection(thisAppType)
}
def getTimeSectionTitle(fieldName, startType){
    def time = settings[startType + 'Time']
    def timeType = settings[startType + 'TimeType']
    def sunType = settings[startType + 'TimeSunType']
    def offset = settings[startType + 'TimeSunOffset']
    def startTypeText = startType.capitalize()
    if(startType == 'stop') startTypeText += 'p'
    
    if(!settings['startTimeType'] && !settings['stopTimeType']) return 'Click to set with schedule (Optional)'
    if(settings['startTime'] && settings['stopTime'] && settings['startTime'] == settings['stopTime']) return '<b>Always</b>'	// Always
    if(startType == 'stop' && timeType == 'none') return '<b>No end</b>'
    if(timeType == 'time'){
        if(time) return '<b>' + startTypeText + 'ing: At ' + Date.parse("yyyy-MM-dd'T'HH:mm:ss", settings[startType + 'Time']).format('h:mm a', location.timeZone) + '</b>'
        return '<b>' + startTypeText + 'ing: At a specific time</b>'		// At a specific time
    }
    if(timeType in ['sunrise','sunset']){
        if(!sunType)  return '<b>Based on ' + timeType + '</b>'
        if(sunType == 'at') return '<b>' + startTypeText + 'ing: ' + sunType.capitalize() + ' ' + timeType + '</b>'
        if(!offset) return '<b>' + startTypeText + 'ing: ' + sunType.capitalize() + ' ' + timeType + '</b>'	//before/after sunrise/set
        if(!ttime[startType]['valid']) return '<b>' + startTypeText + 'ing: ' + offset + ' minutes ' + sunType + ' ' + timeType + '</b>'
        return '<b>' + startTypeText + 'ing: ' + offset + ' minutes ' + sunType + ' ' + timeType + ' (' + getSunriseTime(settings[startType + 'TimeType'], settings[startType + 'TimeSunOffset'], settings[startType + 'TimeSunType']) + ')</b>'
    }
    return ''
}

// End Schedule section
// Begin TimeType

def displayTimeTypeOption(startType){
    if(thisAppType == 'schedule' && startType == 'stop' && !ttime['start']['dateTime']) return
    if(thisAppType != 'schedule' && startType == 'stop' && !ttime['start']['valid']) return

    def fieldName = 'timeType'
    def complete = true
    if(!settings[startType + fieldName.capitalize()]) complete = false
    
    replaceText = startType
    if(startType == 'stop') replaceText += 'p'
    def labelText = ''
    if(startType == 'start' && (!ttime['start']['valid'] || !settings['startTimeType'])) labelText = ''
    if(!ttime[startType]['valid']) labelText = 'Schedule ' + startType

    def fieldTitle = replaceText.capitalize() + 'ing time:'
    if(!complete){
        fieldTitle = startType.capitalize() + ' time?'
        if(startType == 'stop' && thisAppType == 'schedule') fieldTitle = startType.capitalize() + ' time? (Select "Don\'t stop" for none)'
        if(startType == 'stop' && thisAppType != 'schedule') fieldTitle = startType.capitalize() + ' time? (Required with Start time.)'
    }
    fieldTitle = addFieldName(fieldTitle, startType + fieldName.capitalize())
    fieldEnum = getTimeTypeEnumOptions(startType)

    def warningText = ''
    def messageText = ''
    if(!validateSunriseMinutes(startType)) warningText = 'Time ' + settings[startType + 'TimeSunType'] + ' ' + settings[startType + 'TimeType'] + ' is ' + getTimeText(settings[startType + 'TimeSunOffset']) + '. That\'s probably wrong.'
    if(!settings['startTimeType']) messageText = 'Select whether to enter a specific time, or have start time based on sunrise and sunset for the Hubitat location. Required.'
    
    displayOutputMessages('label', labelText)
    displayOutputMessages('warning', warningText)
    input startType + fieldName.capitalize(), 'enum', title: fieldTitle, multiple: false, width: getTypeOptionWidth(startType), options: fieldEnum, submitOnChange:true
    displayOutputMessages('info', messageText)
}
def getTimeTypeEnumOptions(startType){
    if(startType == 'start') return ['time':'Start at specific time', 'sunrise':'Sunrise (at, before or after)', 'sunset':'Sunset (at, before or after)']
    if(thisAppType == 'schedule') return ['none':'Don\'t stop', 'time':'Stop at specific time', 'sunrise':'Sunrise (at, before or after)', 'sunset':'Sunset (at, before or after)']
    return ['time':'Stop at specific time', 'sunrise':'Sunrise (at, before or after)', 'sunset':'Sunset (at, before or after)']

}

// End TimeType
// Begin Time

def displayTimeOption(startType){
    if(settings[startType + 'TimeType'] != 'time') return
    if(startType == 'stop' && settings['stopTimeType'] == 'none') return
    if(startType == 'stop' && !ttime['start']['valid']) return
    
    def fieldName = 'time'

    def fieldTitle = startType.capitalize() + ' time:'
    fieldTitle = addFieldName(fieldTitle, startType + fieldName.capitalize())
    
    def messageText = ''
    if(!settings[startType + fieldName.capitalize()]) messageText = 'Enter the time to ' + startType + ' the schedule in "hh:mm AM/PM" format. Midnight is "am", and noon is "pm". Required.'

    input startType + fieldName.capitalize(), 'time', title: fieldTitle, width: getTypeOptionWidth(startType), submitOnChange:true
    displayOutputMessages('info', messageText)
}

// End Time
// Begin SunriseType

def displaySunriseTypeOption(startType){
    if(!['sunrise','sunset'].contains(settings[startType + 'TimeType'])) return
    if(startType == 'stop' && !ttime['start']['valid']) return
    
    def fieldName = 'timeSunType'
    def complete = true
    if(!settings[startType + fieldName.capitalize()]) complete = false
    
    def fieldTitle = 'At, before or after ' + settings[startType + 'TimeType'] + ' (' + getSunriseTime(settings[startType + 'TimeType']) + ')'
    fieldTitle = addFieldName(fieldTitle, startType + fieldName.capitalize())

    def messageText = ''
    if(!complete) messageText = 'Select whether scheduling starts exactly at ' + settings[startType + 'TimeType'] + ' (currently ' + getSunriseTime(settings[startType + 'TimeType']) + '). To allow entering minutes prior to or after ' + settings[startType + 'TimeType'] + ', select "Before ' + settings[startType + 'TimeType'] + '" or "After ' + settings[startType + 'TimeType'] + '". Required.'

    fieldEnum = ['at':'At ' + settings[startType + 'TimeType'], 'before':'Before ' + settings[startType + 'TimeType'], 'after':'After ' + settings[startType + 'TimeType']]
    
    input startType + fieldName.capitalize(), 'enum', title: fieldTitle, multiple: false, width: getTypeOptionWidth(startType), options: fieldEnum, submitOnChange:true
    displayOutputMessages('info', messageText)
}

// End SunriseType
// Begin SunriseOffset

def displaySunriseOffsetOption(startType){
    if(!['sunrise','sunset'].contains(settings[startType + 'TimeType'])) return
    if(startType == 'stop' && !ttime['start']['valid']) return
    if(!['before','after'].contains(settings[startType + 'TimeSunType'])) return
    
    def fieldName = 'timeSunOffset'
    
    def fieldTitle = 'Minutes ' + settings[startType + 'TimeSunType'] + ' ' + settings[startType + 'TimeType'] + ':'
    fieldTitle = addFieldName(fieldTitle, startType + fieldName.capitalize())
    def message = 'Enter the number of minutes ' + settings[startType + 'TimeSunType'] + ' ' + settings[startType + 'TimeType'] + ' for schedule to ' + startType + '. Required.'
    
    input startType + fieldName.capitalize(), 'number', title: fieldTitle, width: getTypeOptionWidth(startType), submitOnChange:true
    if(!settings[startType + fieldName.capitalize()]) displayInfo(message)
    if(settings[startType + fieldName.capitalize()] && !validateSunriseMinutes(startType)) displayWarning(message)
}

// End SunriseOffset
// Begin IfMode

def displayIfModeOption(){
    if(thisAppType != 'schedule' && !inputDevice) return        // schedule has no input device
    if(thisAppType == 'schedule' && !ttime['start']['time']) return
    if(!settings['advancedSetup'] && !settings['ifMode']) return
    if(!ttime['start']['valid']) return
    if(!ttime['stop']['valid']) return
    if(thisAppType in ['pico','cube'] && !checkAnyDeviceSet()) return

    def fieldName = 'ifMode'
    def complete = true
    if(!settings[fieldName]) complete = false

    sectionTitle = 'Click to select with what Mode (Optional)'
    
    fieldTitle = 'Only with Mode:'
    if(!complete) fieldTitle = 'Only when the Mode is:'

    if(settings[fieldName]) sectionTitle = '<b>Only with Mode: ' + settings[fieldName] + '</b>'

    def messageText = ''
    if(!complete) messageText = 'This will limit the ' + thisAppType + ' from being active to only when Hubitat\'s Mode is as selected. If the Mode changes while the ' + thisAppType + ' is running, the ' + thisAppType + ' will inactivate. You can create another ' + thisAppType + ' "app" to do something else for other Modes.'

    section(hideable: true, hidden: true, sectionTitle){
        displayOutputMessages('info', messageText)
        displayModeSelectField(fieldName, fieldTitle, true, false)
    }
}

// End IfMode
// Begin People

def displayPeopleOption(){
// Add check for if no presense devices in Master
    if(thisAppType != 'schedule' && !inputDevice) return        // schedule has no input device
    if(!settings['advancedSetup'] && !settings['ifPersonHome'] && !settings['ifPersonNotHome']) return
    if(thisAppType == 'schedule' && !ttime['start']['time']) return
    if(!ttime['start']['valid']) return
    if(!ttime['stop']['valid']) return
    if(thisAppType in ['pico','cube'] && !checkAnyDeviceSet()) return

// Can we not just do "join" on the settings[]? Need to test if that works
    def peopleList1=[]
    settings['ifPersonHome'].each{ peopleList1.add(it) }
    withPeople = peopleList1.join(', ')

    def peopleList2 = []
    settings['ifPersonNotHome'].each{ peopleList2.add(it) }
    withoutPeople = peopleList2.join(', ')
    
    hidden = true
    peopleError = compareDeviceLists(settings['ifPersonHome'], settings['ifPersonNotHome'])
    if(peopleError) hidden = false
    
    def sectionTitle = []
    if(!settings['ifPersonHome'] && !settings['ifPersonNotHome']) sectionTitle += 'Click to select with people (Optional)'
    if(settings['ifPersonHome']) sectionTitle += '<b>Only if home: ' + withPeople + '</b>'
    if(settings['ifPersonNotHome']) sectionTitle += '<b>Only if away: ' + withoutPeople + '</b>'
    sectionTitle = sectionTitle.join('<br>')

    def errorText = ''
    def messageText = []
    if(peopleError) errorText = 'You can\'t have the same person home and not home.'
    if(!settings['ifPersonHome'] && !settings['ifPersonNotHome']) messageText += 'This will limit the ' + thisAppType + ' from being active to only when those selected are home and/or away. They can be combined (as if Person A is home AND Person B is away). You can create another ' + thisAppType + ' "app" to do something else for the opposite.'
    if(thisAppType == 'schedule') messageText += 'Schedules will resume/pause based on people present/away. If requirements are met at start time, any stop actions/levels will be applied.'

    section(hideable: true, hidden: hidden, sectionTitle){
        displayOutputMessages('error', errorText)

        def fieldTitle = 'Only if home:'
        if(!settings['ifPersonHome']) fieldTitle = 'Only if any of these people are home (Optional)'
        fieldTitle = addFieldName(fieldTitle, fieldName)
        displayDeviceSelectField('ifPersonHome', fieldTitle, 'capability.presenceSensor', true)

        
        fieldTitle = 'Only if away:'
        if(!settings['ifPersonNotHome']) fieldTitle = 'Only if all of these people are not home (Optional)'
        fieldTitle = addFieldName(fieldTitle, fieldName)
        displayDeviceSelectField('ifPersonNotHome', fieldTitle, 'capability.presenceSensor', true)

        displayOutputMessages('info', messageText)
    }
}

// End People
// Begin Days/Dates section

def displayDaysAndDatesSection(thisAppType){
    if(thisAppType != 'schedule' && !inputDevice) return        // schedule has no input device
    if(thisAppType == 'schedule' && !ttime['start']['time']) return
    if(!settings['advancedSetup'] && !settings['days'] && !settings['includeDates'] && !settings['excludeDates']) return
    if(!ttime['start']['valid']) return
    if(!ttime['stop']['valid']) return
    if(thisAppType in ['pico','cube'] && !checkAnyDeviceSet()) return

// Can we not just do "join" on the settings[]? Need to test if that works
    def dayList=[]
    settings['days'].each{ dayList.add(it) }
    dayText = dayList.join(', ')

    def complete = true
    if(settings['days'] || settings['includeDates'] || settings['excludeDates']) complete = false
    
    hidden = true
    processDates(true)
    def warningText = parent.getDateProcessingErrors(app.label)
    if(warningText) hidden = false

    def sectionTitle = 'Click to set days/dates (optional)'
    if(complete){
        sectionTitle = '<b>Days/Dates:'
        if(settings['days']) sectionTitle += ' ' + dayText
        if(settings['includeDates']) sectionTitle += ' +[included dates]'
        if(settings['excludeDates']) sectionTitle += ' +[excluded dates]'
        sectionTitle += '</b>'
        if(!settings['days'] || !settings['includeDates'] || !settings['excludeDates']) sectionTitle += moreOptions
    }
    
    section(hideable: true, hidden: hidden, sectionTitle){
        displayOutputMessages('warning', warningText)
        displayDaysOption()
        displayIncludeDates()
        displayExcludeDates()
    }
}

// End Days/Dates section
// Begin Days

def displayDaysOption(){
    if(!settings['advancedSetup'] && !settings['days']) return

    fieldName = 'days'
    
    fieldTitle = 'On these days (Optional; defaults to all days):'
    if(!settings[fieldName]) fieldTitle = 'On which days (Optional; defaults to all days)?'
    fieldTitle = addFieldName(fieldTitle, fieldName)

    fieldEnum = ['Monday': 'Monday', 'Tuesday': 'Tuesday', 'Wednesday': 'Wednesday', 'Thursday': 'Thursday', 'Friday': 'Friday', 'Saturday': 'Saturday', 'Sunday': 'Sunday']
    displaySelectField(fieldName, fieldTitle, fieldEnum, true, false)
}

// End Days
// Begin Include Dates

def displayIncludeDates(){
    if(!settings['advancedSetup'] && !settings['includeDates']) return

    fieldName = 'includeDates'

    def fieldTitle = 'Only on dates:'
// This shows milliseconds; need to format as time
    if(thisAppType == 'schedule') fieldTitle = 'Dates on which to run at start time ' + ttime['start']['time'] + ':'
    fieldTitle = addFieldName(fieldTitle, fieldName)

    input fieldName, "textarea", title: fieldTitle, submitOnChange:true
}

// End Include Dates
// Begin Exclude Dates

def displayExcludeDates(){
    if(!settings['advancedSetup'] && !settings['excludeDates']) return

    fieldName = 'excludeDates'

    fieldTitle = 'Not on dates:'
    if(thisAppType == 'schedule') fieldTitle = 'Dates on which to <u>not</u> run ("exclude"):'
    fieldTitle = addFieldName(fieldTitle, fieldName)

    input fieldName, "textarea", title: fieldTitle, submitOnChange:true
    
    currentYear = parent.getCurrentYear(location.timeZone)
    christmasMondayYear = getNextYearWithMondayChristmas(currentYear)
    def messageText = 'Acceptable formats: DDD (Julian days), m/d, m/d/yy, m/d/yyyy, d.m, d.m.yy, or d.m.yyyy. Indicate a range with "-" (e.g. 12/25-1/6).'
    if(!settings[fieldName]) {
        currentYear = parent.getCurrentYear(location.timeZone)
        christmasMondayYear = getNextYearWithMondayChristmas(currentYear)
        messageText = 'Enter which date(s) to allow or restrict this ' + thisAppType + ' routine. "Only on dates" are when this ' + thisAppType + ' will work. \
"Not on" dates are when this ' + thisAppType + ' will not apply. Rules:\n\
    • Year is optional, but would only apply to that <i>one day</i>. If no year is entered, it will repeat annually. \
<i>Example: "12/25/' + (currentYear - 1) + '" will never occur in the future, because that\'s how time works.</i>\n\
    • Use month/day ("mm/dd") format, or day.month ("dd.mm"). You can also use Julian days of the year as a 3-digit number ("ddd"). \
<i>Example: Christmas could be entered as "12/25", "25.12" or "359" (the latter only true for non-leap years, otherwise "360").</i>\n\
    • Separate multiple dates with a comma (or semicolon). \
<i>Example: "12/25, 1/1" is Christmas and New Year\'s Day.</i>\n\
    • Use a hyphen to indicate a range of dates. \
<i>Example: "12/25-1/5" are the 12 days of Christmas.</i>\n\
        • The "days" options above will restrict include the dates. \
<i>Example: Selecting Monday and entering "12/25" as an "only on" date would only allow activation on 12/25/' + christmasMondayYear + ', 12/25/' + getNextYearWithMondayChristmas((christmasMondayYear + 1)) + ', etc. when Christmas is on a Monday.</i>\n\
    • You can mix and match formats (even tho you probably shouldn\'t), and individual dates with ranges. And the order doesn\'t matter. \
<i>Example: "001, 31.10, 12/25/' + currentYear.toString().substring(2) + '-12/31/' + currentYear + '" is every Halloween, Christmas to New Years\' Eve of ' + currentYear + ', and every New Years\' Day.</i>\n\
    • If a date falls within both "only on" and "not on", it will be treated as "not on".</i>'
    }

    displayOutputMessages('info', messageText)
}

// End Exclude Dates
// Begin time validations

def getBaseTime(startType){
    if(!checkTimeComplete(startType)) return false

    def timeType = settings[startType + 'TimeType']
    
    if(!timeType) return false
    if(thisAppType != 'schedule' && startType == 'start' && timeType == 'none') return false
    if(startType == 'stop' && timeType == 'none') return false
    def returnValue
    if(timeType == 'time') returnValue = timeToday(settings[startType + 'Time']).getTime()
    if(timeType == 'sunrise') {
        if(settings[startType + 'TimeSunType'] == 'before') returnValue = parent.getSunrise(settings[startType + 'TimeSunOffset'] * -1, app.label)
        if(settings[startType + 'TimeSunType'] == 'after') returnValue = parent.getSunrise(settings[startType + 'TimeSunOffset'], app.label)
        if(settings[startType + 'TimeSunType'] == 'at') returnValue = parent.getSunrise(0, app.label)
    }
    if(timeType == 'sunset') {
        if(settings[startType + 'TimeSunType'] == 'before') returnValue = parent.getSunset((settings[startType + 'TimeSunOffset'] * -1), app.label)
        if(settings[startType + 'TimeSunType'] == 'after') returnValue = parent.getSunset(settings[startType + 'TimeSunOffset'], app.label)
        if(settings[startType + 'TimeSunType'] == 'at') returnValue = parent.getSunset(0, app.label)
    }
    if(returnValue == null) return false
    if(returnValue - now() < 0) returnValue += parent.CONSTDayInMilli()
    return returnValue
}

def getSunriseTime(startType, sunOffset = 0, sunriseType = 'at'){
    if(startType == 'sunrise' && sunriseType == 'before' && sunOffset) return new Date(parent.getSunrise((sunOffset * -1), app.label)).format('hh:mm a', location.timeZone)
    if(startType == 'sunrise' && sunriseType == 'after' && sunOffset) return new Date(parent.getSunrise(sunOffset, app.label)).format('hh:mm a', location.timeZone)
    if(startType == 'sunset' && sunriseType == 'before' && sunOffset) return new Date(parent.getSunset((sunOffset * -1), app.label)).format('hh:mm a', location.timeZone)
    if(startType == 'sunset' && sunriseType == 'after' && sunOffset) return new Date(parent.getSunset(sunOffset, app.label)).format('hh:mm a', location.timeZone)
    if(startType == 'sunrise' && sunriseType == 'at') return new Date(parent.getSunrise(0, app.label)).format('hh:mm a', location.timeZone)
    if(startType == 'sunset' && sunriseType == 'at') return new Date(parent.getSunset(0, app.label)).format('hh:mm a', location.timeZone)  
}
def checkTimeComplete(startType){
    if(thisAppType != 'schedule' && !settings[startType + 'TimeType']) return true
    if(thisAppType == 'schedule' && !settings[startType + 'TimeType']) return false
    if(startType == 'stop' && settings[startType + 'TimeType'] == 'none') return true
    if(thisAppType != 'schedule' && startType == 'start' && settings[startType + 'TimeType'] == 'none') return true
    if(settings[startType + 'TimeType'] == 'time' && settings[startType + 'Time'] != null) return true
    if(settings[startType + 'TimeType'] == 'time') return false
    if(settings[startType + 'TimeType'] in ['sunrise','sunset'] && !settings[startType + 'TimeSunType']) return false
    if(settings[startType + 'TimeType'] in ['sunrise','sunset'] && settings[startType + 'TimeSunType'] == 'at') return true
    if(settings[startType + 'TimeSunOffset']) return true
    return false
}
def checkTimeValid(startType){
    if(!checkTimeComplete(startType)) return false
    if(!validateSunriseMinutes(startType)) return false
    return true
}
def validateSunriseMinutes(startType){
    if(settings[startType + 'TimeType'] != 'sunrise' && settings[startType + 'TimeType'] != 'sunset') return true
    if(!settings[startType + 'TimeSunType']) return true
    if(!settings[startType + 'TimeSunOffset']) return true
    // If sunrise/set offset is negative, make positive and invert before/after
    if(settings[startType + 'TimeSunOffset'] < 0){
        if(settings[startType + 'TimeSunType'] == 'before') {
            app.updateSetting(startType + 'TimeSunType', [type:'enum', value:'after'])
        } else if(settings[startType + 'TimeSunType'] == 'after'){
            app.updateSetting(startType + 'TimeSunType', [type:'enum', value:'before'])
        }
        app.updateSetting(startType + 'TimeSunOffset', [type:'number', value:settings[startType + 'TimeSunOffset'] * -1])
    }
    if(settings[startType + 'TimeSunOffset'] > 719) return false
    return true
}

// End time validations
// Begin Device State section
                                     
def displayActionOption(){
// Need to add sensor's field here
    if(thisAppType != 'schedule') return
    if(!settings['outputDevice']) return
    if(!settings['startTimeType']) return
    if(!ttime['start']['valid']) return
    if(!ttime['stop']['valid']) return

    def sectionTitle = []
    def startTitle = ''
    def stopTitle = ''
    plainStartAction = getPlainAction(settings['startAction'])
    plainStopAction = getPlainAction(settings['stopAction'])
    if(!settings['startAction'] && !settings['stopAction']) sectionTitle[0] = '<b>Set action to perform on start/stop</b>'
    if(settings['startAction']) sectionTitle[0] = '<b>When starting: ' + plainStartAction.capitalize() + '</b>'
    if(settings['stopAction']) sectionTitle[1] = '<b>When stopping: ' + plainStartAction.capitalize() + '</b>'
    if(settings['startAction'] == 'none' && !ttime['stop']['dateTime']) sectionTitle[0] = '<b>Doing nothing</b>'
    if(settings['startAction'] && settings['startAction'] == 'none' && ttime['stop']['dateTime'] && settings['stopAction'] && settings['stopAction'] == 'none') sectionTitle[0] = '<b>When starting: Doing nothing</b>'
    if(settings['startAction'] && settings['startAction'] != 'none' && settings['stopAction'] == 'none' && ttime['stop']['dateTime']) sectionTitle[1] = '<b>When stopping: Doing nothing</b>'
    sectionTitle = sectionTitle.join('<br>')

    def warningText = ''
    if(settings['startTimeType'] && ttime['start']['dateTime'] == ttime['stop']['dateTime'] && settings['stopAction'] && settings['stopAction'] != 'none') warningText = 'Having the same time for start and stop makes it a daily schedule means it never stops, it just starts over, so you can\'t have a stop action.'

    hidden = true
    if(!settings['startAction']) hidden = false
    if(ttime['stop']['valid'] && !settings['stopAction']) hidden = false
    if(warningText) hidden = false

    section(hideable: true, hidden: hidden, getActionSectionTitle()){
        displayOutputMessages('warning', warningText)
        displayActionField('start')
        displayActionField('stop')
    }
}
def getPlainAction(action){
    if(!action) return 'perform action'
    if(action == 'none') return 'do nothing'
    if(action == 'on') return 'turn on'
    if(action == 'off') return 'turn off'
    if(action == 'toggle') return 'toggle'
    if(action == 'lock') return 'lock'
    if(action == 'unlock') return 'unlock'
}

// End Device State section
// Begin Action section
                          
def displayActionField(startType){
// Need to add sensor's field here
    if(thisAppType != 'schedule') return
    if(!ttime['start']['valid']) return
    if(!ttime['stop']['valid']) return
    if(startType == 'stop' && !ttime['stop']['dateTime']) return

    fieldName = startType + 'Action'
    complete = true
    if(!settings[fieldName]) complete = false
    
    def fieldTitle = 'On ' + startType
    def devicesText = 'device'
    if(settings['outputDevice'].size() > 1) devicesText = 'devices'
    if(!complete && startType == 'start') fieldTitle = 'When starting, do what with the ' + devicesText + ' (click to select)?'
    if(!complete && startType == 'stop') fieldTitle = 'When stopping, do what with the ' + devicesText + ' (click to select)?'
    
    fieldOptions = getActionOptionsList()
    displaySelectField(fieldName, fieldTitle, fieldOptions, false, required = true)
}
def getActionOptionsList(){
    return ['none': 'Don\'t turn on or off (leave as is)','on': 'Turn On', 'off': 'Turn Off', 'toggle': 'Toggle']
}
                                     
// End Device State section
                                    
def getTypeOptionWidth(startType){
    if(!settings[startType + 'TimeType']) return 12
    if(startType == 'stop' && settings[startType + 'TimeType'] == 'none') return 12
    if(settings[startType + 'TimeSunType'] && settings[startType + 'TimeSunType'] != 'at') return 4
    return 6
}

def displayTextField(fieldName, fieldTitle, fieldType, required = true){
    width = 10
    if(!settings[fieldName]) width = 12
    fieldTitle = addFieldName(fieldTitle, fieldName)
    if(settings[fieldName]) displayOutputMessages('label', fieldTitle, 2)
    if(required && !settings[fieldName]) displayOutputMessages('highlight', fieldTitle)
    if(!required && !settings[fieldName]) displayOutputMessages('label', fieldTitle)
    input name: fieldName, type: fieldType, title: '', width:width, submitOnChange:true
}
def displayBoolField(fieldName, fieldTitleTrue, fieldTitleFalse, required = true, defaultValue = false){
    if(!fieldTitleTrue) fieldTitleTrue = ''
    if(!fieldTitleFalse) fieldTitleFalse = ''
    if(required && fieldTitleTrue) fieldTitleTrue = displayOutputMessages('highlight', fieldTitleTrue)
    if(fieldTitleTrue) fieldTitle = fieldTitleTrue
    if(required) fieldTitle += ' ' + fieldTitleFalse
    if(!required) fieldTitle += '<br> ' + fieldTitleFalse
    fieldTitle = addFieldName(fieldTitle, fieldName)
    input name: fieldName, type: 'bool', title:fieldTitle, defaultValue:defaultValue, submitOnChange:true
}
def displaySelectField(fieldName, fieldTitle, options, multiple = false, required = true, button = '', width = 12){
    if(button) width--
    if(settings[fieldName]) width = width - 2
    fieldTitle = addFieldName(fieldTitle, fieldName)
    if(settings[fieldName]) displayOutputMessages('label', fieldTitle, 2)
    if(required && !settings[fieldName]) displayOutputMessages('highlight', fieldTitle)
    if(!required && !settings[fieldName]) displayOutputMessages('label', fieldTitle)
    input name: fieldName, type: 'enum', title: '', options: options, width:width, multiple: multiple, submitOnChange:true
    if(button) displayFilterButton(button)
}
def displayDeviceSelectField(fieldName, fieldTitle, capability, multiple, button = ''){
    width = 12
    if(button) width = 11
    fieldTitle = addFieldName(fieldTitle, fieldName)
    input name: fieldName, type: capability, title:fieldTitle, multiple: multiple, submitOnChange:true, width: width
    if(button) displayFilterButton(button)
}
def displayModeSelectField(fieldName, fieldTitle, multiple = false, required = true){
    width = 10
    if(!settings[fieldName]) width = 12
    fieldTitle = addFieldName(fieldTitle, fieldName)
    if(settings[fieldName]) displayOutputMessages('label', fieldTitle, 2)
    if(required && !settings[fieldName]) displayOutputMessages('highlight',fieldTitle)
    if(!required && !settings[fieldName]) displayOutputMessages('label', fieldTitle)
    input name: fieldName, type: 'mode', title: '', width:width, multiple: multiple, submitOnChange:true
}

def appButtonHandler(buttonValue){
    switch(buttonValue) {
        case 'inputDeviceFilter':
        if(!state[buttonValue + 'Value']){
            state[buttonValue + 'Value'] = true
            return
        }
            state[buttonValue + 'Value'] = false
        return
        case 'outputDeviceFilter':
        if(!state[buttonValue + 'Value']){
            state[buttonValue + 'Value'] = 1
            return
        }
        if(state[buttonValue + 'Value'] == 1){
            state[buttonValue + 'Value'] = 2
            return
        }
            state.remove(buttonValue + 'Value')
        return
        case 'inputDeviceTypeFilter':        //used only by sensor app
        if(!state[buttonValue + 'Value']){
            state[buttonValue + 'Value'] = true
            return
        }
            state[buttonValue + 'Value'] = false
        return
        case 'averageButton':        //used only by sensor app
        if(!state[buttonValue + 'Value']){
            state[buttonValue + 'Value'] = true
            return
        }
            state[buttonValue + 'Value'] = false
        return
        case 'multipleOptionsButton':        //used only by sensor app
        if(!state[buttonValue + 'Value']){
            state[buttonValue + 'Value'] = true
            return
        }
            state[buttonValue + 'Value'] = false
        return
    }
}

def displayFilterButton(buttonName){
    if(buttonName == 'inputDeviceFilter'){
        if(state[buttonName + 'Value']) {
            input buttonName, 'button', title: filterYesIcon + ' Filter', width:1
        }
        if(!state[buttonName + 'Value']){
            input buttonName, 'button', title: filterNoIcon + ' Filter', width:1
        }
        return
    }
    if(buttonName == 'outputDeviceFilter'){
        if(!state[buttonName + 'Value']) {
            input buttonName, 'button', title: filterSwitchIcon + ' Filter', width:1
        }
        if(state[buttonName + 'Value'] == 1){
            input buttonName, 'button', title: filterLightIcon + ' Filter', width:1
        }
        if(state[buttonName + 'Value'] == 2){
            input buttonName, 'button', title: filterColorIcon + ' Filter', width:1
        }
        return
    }
    if(buttonName == 'inputDeviceTypeFilter'){
        if(state[buttonName + 'Value']) {
            input buttonName, 'button', title: filterYesIcon + ' Filter', width:1
        }
        if(!state[buttonName + 'Value']){
            input buttonName, 'button', title: filterNoIcon + ' Filter', width:1
        }
        return
    }
    if(buttonName == 'averageButton'){
        if(state[buttonName + 'Value']) {
            input buttonName, 'button', title: filterNoMergeIcon, width:1
        }
        if(!state[buttonName + 'Value']){
            input buttonName, 'button', title: filterMergeIcon, width:1
        }
        return
    }
    if(buttonName == 'multipleOptionsButton'){
        if(state[buttonName + 'Value']) {
            input buttonName, 'button', title: filterMergeIcon, width:1
        }
        if(!state[buttonName + 'Value']){
            input buttonName, 'button', title: filterNoMergeIcon, width:1
        }
        return
    }
}
//Used in UI tooltip example getCurrentYear(location.timeZone)
def getNextYearWithMondayChristmas(currentYear) {
    def mondayChristmas = false
    while (!mondayChristmas) {
        currentYear++
        christmas = parent.getCalendar(currentYear, 12, 25, location.timeZone)
        if (parent.getCalendarWeekday(christmas, location.timeZone) == 'Monday') mondayChristmas = true
        
    }
    return currentYear
}

// Date map is [yyyy:[ddd, ddd, ddd......]]
def checkIncludeDates(){
    if(!atomicState?.includeDates) return true
    currentYear = parent.getCurrentYear(location.timeZone)
    
    if(!atomicState.includeDates?."$currentYear") processDates()        // If a new year
    if(!atomicState?.includeDates) return true 
    
    if(atomicState.includeDates."$currentYear".contains(new Date(now()).format('D', location.timeZone).toInteger())) return true
}

def processDates(retrieveErrors = false){
    atomicState.remove('includeDates')
    if(!settings['days'] && !settings['includeDates'] && !settings['excludeDates']) return
    currentYear = parent.getCurrentYear(location.timeZone)
    includeDatesValue = settings['includeDates']
    if(!settings['includeDates'] && (settings['days'] || settings['excludeDates'])) includeDatesValue = ''
    dateMap = parent.processDates(includeDatesValue, settings['excludeDates'], settings['days'], retrieveErrors, app.label)
    if(dateMap == null) return
    atomicState.'includeDates' = [(currentYear):dateMap]
    setScheduleProcessDates()
}


// Only thing really neede is:
// 1) If schedule is not running, remove itself from Table
// 2) Run Daily Start Schedule and let it deal with restarting a schedule
def handleSystemBoot(){
    initialize()
}

// Called from setScheduleTime
// Does not let zero values trigger incremental schedules
// Need to determine what filters zero values from  Start (+Resume) and Stop Schedule
def checkIfIncremental(){
    if(thisAppType != 'schedule') return
    if(!settings['startTimeType']) return
    if(settings['startTimeType'] == 'none') return		// Not currently possible, but if non-schedule apps get support incremental...
    if(!settings['stopTimeType']) return
    if(settings['stopTimeType'] == 'none')  return
    // These below disclude zero values (with UI Settings, zeros should be ignored)
    if(settings['startBrightnessLevel'] && settings['stopBrightnessLevel']) return true
    if(settings['startColorTemperatureLevel'] && settings['stopColorTemperatureLevel']) return true
    if(settings['startHueLevel'] && settings['stopHueLevel'] && settings['startHueLevel'] != settings['stopHueLevel']) return true
    if(settings['startSaturationLevel'] && settings['stopSaturationLevel'] && settings['startSaturationLevel'] != settings['stopSaturationLevel']) return true
    return false
}

def getEnvironmentActive(){
    if(!atomicState.environmentActive) return
    if(!checkIncludeDates()) return
    return true
}
// Called by subscribe events
def setEnvironmentActive(evt){
    if(settings['ifMode'] && !settings['ifMode'].contains(location.mode)) {
        atomicState.environmentActive = false
        return
    }
    if(!parent.checkAnyPeopleHome(settings['ifPersonHome'], app.label)) {
        atomicState.environmentActive = false
        return
    }
    if(!parent.checkAllPeopleNotHome(settings['ifPersonNotHome'], app.label)) {
        atomicState.environmentActive = false
        return
    }
    atomicState.environmentActive = true
}

// startTime = time of day (no date) for start
// stopTime = time of day (no date) for stop
// stopDateTime = date and time for stop
// startDateTime = date and time for stop
// totalTime = duration of schedule in milliseconds
// baseFrequency = incermental schedule frequency in milliseconds
// continuous
def setScheduleTime(){
    atomicState.remove('startTime')
    atomicState.remove('startDateTime')
    atomicState.remove('stopTime')
    atomicState.remove('stopDateTime')
    atomicState.remove('totalTime')
    atomicState.remove('continuous')
    atomicState.remove('baseFrequency')
    atomicState.remove('lastIncrementalActive')
    continuous = false
    

    ttime = [:]
    def startTime = 0
    ttime['start'] = [:]
    ttime['start']['dateTime'] = getBaseTime('start')
    if(!ttime['start']['dateTime']) return
    ttime['start']['time'] = parent.getTimeOfDayInMillis(ttime['start']['dateTime'], app.label)
    if(ttime['start']['time'] == 0) atomicState.startTime = ttime['start']['time'] + 1      // Avoid 0 for midnight
    if(ttime['start']['time'] != 0) atomicState.startTime = ttime['start']['time']
    if(thisAppType == 'schedule') atomicState.startDateTime = ttime['start']['dateTime']

    if(thisAppType != 'schedule'){
        unschedule('refreshScheduleTime')
        // 2:30am
        setScheduleEvent('', java.time.LocalDate.now(location.timeZone.toZoneId()).plusDays(1).atStartOfDay(location.timeZone.toZoneId()).plusHours(2).plusMinutes(30).toInstant().toEpochMilli(), 'refreshScheduleTime', '', true)    // Schedule setting time every for each day at 2:30am, to keep sunrise/set accurate (should randomize time)
    }

    ttime['stop'] = [:]
    if(!settings['stopTimeType']) return

    ttime['stop']['dateTime'] = getBaseTime('stop')
    ttime['stop']['time'] = parent.getTimeOfDayInMillis(ttime['stop']['dateTime'], app.label)
    //if(thisAppType == 'schedule' && ttime['stop']['time'] && ttime['start']['time'] > ttime['stop']['time']) ttime['stop']['time'] += parent.CONSTDayInMilli()     // Might should make this a Do Until

    if(ttime['stop']['time'] == 0) atomicState.stopTime = ttime['stop']['time'] + 1      // Avoid 0 for midnight
    if(ttime['stop']['time'] != 0) atomicState.stopTime = ttime['stop']['time']

    if(thisAppType == 'schedule'){
        if(checkIfIncremental()) continuous = true
        atomicState.continuous = continuous
    }

    if(thisAppType == 'schedule') atomicState.stopDateTime = ttime['stop']['dateTime']
    
    if(!continuous) return        // This also returns for not schedule apps (pico, etc)
    
    ttime['total'] = ttime['stop']['time'] - ttime['start']['time']
    if(ttime['total'] < 2) ttime['total'] += parent.CONSTDayInMilli()
    
    def minimumFrequency = parent.CONSTScheduleMinimumActiveFrequencyMilli()
    baseFrequency = Math.round(ttime['total'] / parent.CONSTScheduleMaximumIncrements())
    if(baseFrequency < minimumFrequency) baseFrequency = minimumFrequency
    atomicState.baseFrequency = baseFrequency
    
    if(ttime['total']) atomicState.totalTime = ttime['total']
}

def getScheduleTime() {
    ttime = [:]
    ttime['start'] = ['time': atomicState.startTime,
            'dateTime': atomicState.startDateTime]
    ttime['stop'] = ['time': atomicState.stopTime,
            'dateTime': atomicState.stopDateTime]
    ttime['total'] = atomicState.totalTime
    continuous = atomicState.continuous
    baseFrequency = atomicState.baseFrequency
    if(continuous && atomicState.incrementalRuns == null) atomicState.incrementalRuns = 0
    if(continuous && atomicState.incrementalChanges == null) atomicState.incrementalChanges = 0
    incrementalChanges = atomicState.incrementalChanges
    incrementalRuns = atomicState.incrementalRuns
    if(thisAppType == 'schedule' && atomicState.lastIncrementalActive == null) atomicState.lastIncrementalActive = true
    lastIncrementalActive = atomicState.lastIncrementalActive
}

def setScheduleProcessDates(){
    unschedule('processDates')
    if(!settings['includeDates'] && !settings['excludeDates'] && !settings['days']) return
    //test with 2:30am java.time.LocalDate.now(location.timeZone.toZoneId()).plusDays(1).atStartOfDay(location.timeZone.toZoneId()).plusHours(2).plusMinutes(30).toInstant().toEpochMilli() 
    nextYearTimestamp = java.time.Year.now().plusYears(1).atDay(1).atStartOfDay(location.timeZone.toZoneId()).toInstant().toEpochMilli() + 1
    setScheduleEvent('', nextYearTimestamp, 'processDates', '', true)
    putLog(new Exception(), 'trace', 'Scheduled updating days, include dates and/or exclude dates for next year: ' + nextYearTimestamp)
}

// This needs to be removed and put in "common" functions
// parent call and call back to child is too much to do just this 
def setScheduleEvent(timeMillis = 0, timeValue = '', functionName, parameters, overwrite = false){
    // noPerformDisableCheck is reversed, so that null does not equal False
    // true = not check, False = check
    if(!timeMillis && !timeValue) {
        putLog(new Exception(), 'error', 'Failed to set schedule for ' + functionName + '.)')
        return
    }
    if(!parameters) parameters = ''
    if(timeMillis && timeMillis < 0) {
        putLog(new Exception(), 'warn', 'setScheduleEvent given negative timeMillis (' + functionName + ' timeMillis = ' + timeMillis + ')')
        return
    }

    def currentTimeMillis = ''
    def targetTimeMillis = ''
    def parametersMap = [:]

    if(timeValue) {
        currentTimeMillis = now()
        targetTimeMillis = new Date(timeValue).time
        timeMillis = targetTimeMillis - currentTimeMillis
        if(timeMillis < 0) timeMillis += parent.CONSTDayInMilli()
    }

    if(parameters) parametersMap = ['data':parameters]
    parametersMap['overwrite'] = overwrite

    runInMillis(timeMillis, functionName, parametersMap)
}

def getDeviceName(singleDevice){
    if(!singleDevice) return
    if(singleDevice.label) return singleDevice.label
    return singleDevice.name
}

def performToggle(singleDevice, action){
    if(action != 'on' && action != 'off' && action != 'toggle') return
    if(action == 'on') return action
    if(action == 'off') return action
    if(parent.checkIsOn(singleDevice, app.label)) return 'off'
    return 'on'
}

def checkLog(type){
    logLevel = getLogLevel()
    if(!logLevel) return
    switch(type) {
        case 'error':
        return true
        case 'warn':
        if(logLevel > 1) return true
        break
        case 'info':
        if(logLevel > 2) return true
        break
        case 'trace':
        if(logLevel > 3) return true
        break
        case 'debug':
        if(logLevel > 4 ) return true
        break
    }
    return false
}

//message is the log message, and is not required
//type is the log type: error, warn, info, debug, or trace, not required; defaults to trace
def putLog(Exception e, type = 'debug', message = null){
    if(!checkLog(type)) return
    def line = getExceptionMessageWithLine(e).substring(34)     // remove "java.lang.Exception: null on line"
    return parent.putLog(line, type, message, app.label, getLogLevel(), true)
}
