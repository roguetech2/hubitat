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
*  Version: 0.7.2.47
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
    return 5
}

setUILinks()

preferences {
    if(!settings) settings = [:]
    thisAppType = 'schedule'
    thisDescription = 'schedule'        // Used with schedule, people, ifMode
    thisDescriptionPlural = 'schedule'

    anyErrors = false
    
    ttime = [:]		//Complete is all fields entered, valid is complete with all fields valid, time is actual time
    ttime['start'] = [:]
    ttime['stop'] = [:]
    ttime['start']['dateTime'] = getBaseTime('start')
    ttime['start']['valid'] = checkTimeValid('start')
    ttime['stop']['dateTime'] = getBaseTime('stop')
    ttime['stop']['valid'] = checkTimeValid('stop')
    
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
    if(settings['startHueLevel'] && settings['stopHueLevel'] && !settings['hueDirection']) return false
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

// BEGIN startAction/stopAction (On/Off/etc)
def displayActionOption(){
    if(!settings['outputDevice']) return
    if(!settings['startTimeType']) return
    if(!ttime['start']['valid']) return
    if(!ttime['stop']['valid']) return

    def warningMessage = ''
    if(settings['startTimeType'] && ttime['start']['dateTime'] == ttime['stop']['dateTime'] && settings['stopAction'] && settings['stopAction'] != 'none') warningMessage = 'Having the same time for start and stop makes it a daily schedule means it never stops, it just starts over, so you can\'t have a stop action.'

    hidden = true
    if(!settings['startAction']) hidden = false
    if(ttime['stop']['valid'] && !settings['stopAction']) hidden = false
    if(warningMessage) hidden = false

    section(hideable: true, hidden: hidden, getActionSectionTitle()){
        displayMessage('',warningMessage)
        displayActionField('start')
        displayActionField('stop')
    }
}
def getActionSectionTitle(){
    def sectionTitle = ''
    plainStartAction = getPlainAction(settings['startAction'])
    plainStopAction = getPlainAction(settings['stopAction'])
    if(!settings['startAction'] && !settings['stopAction']) return '<b>Set action to perform on start</b>'
    if(settings['startAction'] == 'none' && ttime['stop']['dateTime']) return '<b>Doing nothing</b>'
    sectionTitle = ''
    if(settings['startAction']) sectionTitle = '<b>When starting: ' + plainStartAction.capitalize() + '</b>'
    if(!settings['stopAction']) return sectionTitle
    if(settings['stopAction'] && ttime['stop']['dateTime']) sectionTitle += '<br><b>When stopping: ' + plainStopAction.capitalize() + '</b>'
    return sectionTitle
}
def displayActionField(startType){
    if(!ttime['start']['valid']) return
    if(!ttime['stop']['valid']) return
    if(startType == 'stop' && !ttime['stop']['dateTime']) return

    fieldName = startType + 'Action'
    displayActionFieldComplete(startType, fieldName)
    displayActionFieldIncomplete(startType, fieldName)
 }
def displayActionFieldComplete(startType, fieldName){
    if(!settings[fieldName]) return
    fieldTitle = 'On ' + startType
    fieldOptions = getActionOptionsList()
    displaySelectField(fieldName, fieldTitle, fieldOptions, false, required = true)

 }
def displayActionFieldIncomplete(startType, fieldName){
    if(settings[fieldName]) return
    app.removeSetting(fieldName)
    devicesText = 'device'
    if(settings['outputDevice'].size() > 1) devicesText = 'devices'
    fieldTitle = 'When starting, do what with the ' + devicesText + ' (click to select)?'
    if(startType == 'stop') fieldTitle = 'When stopping, do what with the ' + devicesText + ' (click to select)?'
    fieldOptions = getActionOptionsList()
    displaySelectField(fieldName, fieldTitle, fieldOptions, false, required = true)
 }
 def getActionOptionsList(){
    return ['none': 'Don\'t turn on or off (leave as is)','on': 'Turn On', 'off': 'Turn Off', 'toggle': 'Toggle']
}
// END start/stopAction (On/Off/etc)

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
        displayMessage('',warningMessage, errorMessage)
        displayLevelsField(levelType,'start')
        displayLevelsField(levelType,'stop')
        displayMessage(infoMessage)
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
        if(!parent.validateHue(settings['startHueLevel'])) displayError('Start hue must be from 1 to 360. Correct start hue.')
        if(!parent.validateSaturation(settings['startSaturationLevel'])) displayError('Start saturation must be from 1 to 100. Correct start saturation.')
        if(!parent.validateHue(settings['stopHueLevel'])) displayError('Stop hue must be from 1 to 360. Correct stop hue.')
        if(!parent.validateSaturation(settings['stopSaturationLevel'])) displayError('Stop saturation must be from 1 to 100. Correct stop saturation.')
        
        if(settings['startHueLevel'] && settings['startHueLevel'] == settings['stopHueLevel']) displayWarning('Starting and ending hue are both set to ' + settings['startHueLevel'] + '. This won\'t hurt anything, but the Stop hue setting won\'t actually <i>do</i> anything.')
        if(settings['startSaturationLevel'] && settings['startSaturationLevel'] == settings['stopSaturationLevel']) displayWarning('Starting and ending saturation are both set to ' + settings['startSaturationLevel'] + '. This won\'t hurt anything, but the Stop saturation setting won\'t actually <i>do</i> anything.')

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
            displayInfo(message)
        } else {
            displayError(message)
        }
        displayLevelsField('saturation', 'start')
        displayLevelsField('saturation', 'stop')

        if(settings['startSaturationLevel'] && settings['stopSaturationLevel']) message = 'Saturation is the percentage amount of color tint displayed, from 1 to 100, where 1 is hardly any color tint and 100 is full color. If entering both starting and ending saturation, it will transition from starting to ending saturation for the duration of the schedule.'
        if(!settings['startSaturationLevel'] || !settings['stopSaturationLevel']){
            message = 'Saturation is the percentage amount of color tint displayed, from 1 to 100, where 1 is hardly any color tint and 100 is full color.'
            if(ttime['stop']['dateTime']) message += ' If entering both starting and ending saturation, it will transition from starting to ending saturation for the duration of the schedule.'
            message += ' Optional.'
        }
        displayInfo(message)
    }
}

def displayHueDirection(){
    if(!settings['startHueLevel']) return
    if(!settings['stopHueLevel']) return
    if(!ttime['stop']['dateTime']) app.removeSetting('hueDirection')
    
    if(settings['startHueLevel'] == settings['stopHueLevel']){
        displayWarning('Start and stop Hue are the same value. Stop Hue will not have any affect.')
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
    if(!settings[fieldName]) fieldTitle = highlightText(fieldTitle)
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

def getPlainAction(action){
    if(!action) return 'perform action'
    if(action == 'none') return 'do nothing'
    if(action == 'on') return 'turn on'
    if(action == 'off') return 'turn off'
    if(action == 'toggle') return 'toggle'
    if(action == 'lock') return 'lock'
    if(action == 'unlock') return 'unlock'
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

def installed() {
    app.updateLabel(parent.appendChildAppTitle(app.getLabel(), 'Time'))
    updated()
}

// In updated, if schedule should be active, runDailyStartSchedule (and let it reset everything)
// In updated, if not schedule active, reset vars, clear schedules (including dates) and run setStartSchedule + setStopSchedule
// setTime does not need to be reset
def updated() {
    putLog(542,'info','^ Updated ^')
    thisAppType = 'schedule'
    app.updateLabel(parent.appendChildAppTitle(app.getLabel(), 'Time'))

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
        putLog(560, 'debug', 'Schedule is current; running schedule start.')
        runDailyStartSchedule()
        return
    } else {
    	setStartSchedule()
    }
    setStopSchedule()

    putLog(568,'info','¬ Updated ¬')
}

def uninstalled(){
    unschedule()
    parent.clearTableByAppId('schedule', app.id, app.label)
}
// If atomicState.start is in the past, then run runDailyStartSchedule (and let it reset everything)
// If atomicState.start is not in the past, and schedule is active, just resume incremental
// If atomicState.start is not in the past, and schedule is not active, reset vars, and run setStartSchedule + setStopSchedule (just to clean slate it)
// Do not need to rest ttime[][time] except with updated
def initialize() {
    putLog(580,'info','^ Initialize ^')
    thisAppType = 'schedule'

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
    
    putLog(601,'info','¬ Initialize ¬')
}
def handleStateChange(event){
    if(checkOwnEvent(event, 'state', event.value)) return
    parent.updateTableCapturedState(event.device, event.value, 'time', app.id, app.label)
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
    putLog(656, 'trace', 'Scheduling start to run in ' + getTimeText(timeMillis) + '.')
    
    return true
}

def setStopSchedule(){
    if(!ttime['stop']['dateTime']) return
    
    timeMillis = ttime['stop']['dateTime'] - now()
    if(timeMillis < 0) timeMillis += parent.CONSTDayInMilli()
    setScheduleEvent(timeMillis, '', 'runDailyStopSchedule', '', true)
    putLog(667, 'trace', 'Scheduling stop to run in ' + getTimeText(timeMillis) + '.')

    return true
}

// Performs actual changes at time set with startAction
// Called only by schedule set in incrementalSchedule
def runDailyStartSchedule(){
    putLog(675, 'info', '^ runDailyStartSchedule ^')
    thisAppType = 'schedule'
    atomicState.remove('incrementalRuns')
	atomicState.remove('incrementalChanges')

    setScheduleTime()
    setStartSchedule()        // Reschedule
    setStopSchedule()    // Need to do this for first time it runs (could be in initialize instead)

    if(settings['stopTimeType'] && settings['stopTimeType'] != 'none') setScheduleTime()
    if(continuous) {
        setScheduleEvent(baseFrequency, '', 'runIncrementalSchedule', '', true)
        putLog(687, 'trace', 'Initiating incremental schedule in ' + getTimeText(baseFrequency) + '.')
        atomicState.lastIncrementalActive = true
    }

    if(!getEnvironmentActive()) {
        putLog(692, 'trace', 'Schedule environment is inactive; suspending schedule.')
        if(ttime['stop']['time']) atomicState.activeAtStart = false
        if(continuous) atomicState.lastIncrementalActive = false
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
    parent.mergeMapToTableMulti(settings['outputDevice'], 'schedule', scheduleMap, app.label)
    settings['outputDevice'].each{singleDevice->
        clearNonScheduleFromTable(singleDevice.id, scheduleMap) // clear out any "manual overrides"
        stateValue = performToggle(singleDevice, settings['startAction'])
        parent.mergeMapToTableSingle(singleDevice, 'state', stateValue, app.label)
        if(stateValue) {
            if(stateLogMessage) stateLogMessage += ', '
            stateLogMessage += '[' + singleDevice + '] ' + stateValue
        }
        //if(stateValue || parent.checkIsOn(singleDevice, app.label)) parent.setDeviceSingle(singleDevice, app.id, app.label)
    }
    setLastActionTime()
    parent.setDeviceMulti(settings['outputDevice'], 'time', app.id, app.label)

    if(!ttime['stop']['time']) {
        atomicState.remove('startTime')
        atomicState.remove('startDateTime')
        clearScheduleDevicesFromTable()
    }
    if(scheduleMap || stateLogMessage) logMessage = 'Schedule start setting device actions ' + stateLogMessage + ' and applying these settings: ' + scheduleMap
    if(!scheduleMap && !stateLogMessage) logMessage = 'Schedule start not doing anything'
    if(ttime['stop']['time']) logMessage += '. Stopping in ' + getTimeText(ttime['total']) + '.'
    if(logMessage) putLog(730, 'trace', logMessage)
    putLog(731, 'info', '¬ runDailyStartSchedule ¬')
}

// Performs actual changes at time set with startAction
// Called only by schedule set in incrementalSchedule
def runDailyStopSchedule(){
    putLog(737, 'info', '^ runDailyStopSchedule')
    unschedule('runIncrementalSchedule')
    thisAppType = 'schedule'
    setScheduleTime()
    setStopSchedule()
    
    if(!atomicState.activeAtStart) {
        putLog(744, 'trace', 'Inactive at start; skipping stop actions.')
        return
    }

    if(settings['stopMode']) parent.changeMode(settings['stopMode'], app.label)
    
    if(!settings['outputDevice']) {
    	setLastActionTime()
        putLog(752, 'info', '¬ runDailyStopSchedule ¬')
        return
    }

    def logMessage = ''
    def scheduleMap = buildAllLevelMaps('stop')
    def stateValue = ''
    parent.mergeMapToTableMulti(settings['outputDevice'], 'schedule', scheduleMap, app.label)
    settings['outputDevice'].each{singleDevice->
        stateValue = performToggle(singleDevice, settings['stopAction'])
        parent.mergeMapToTableSingle(singleDevice, 'state', stateValue, app.label)
        if(stateValue) {
            if(logMessage) logMessage += ', '
            logMessage += '[' + singleDevice + '] ' + stateValue
        }
    }
    setLastActionTime()
    parent.setDeviceMulti(settings['outputDevice'], 'time', app.id, app.label)
    if(scheduleMap || logMessage) logMessage = 'Schedule stop setting device actions ' + logMessage + ' and applying these settings: ' + scheduleMap
    if(!scheduleMap && !logMessage) logMessage = 'Schedule stop not doing anything.'
    if(getLogLevel() == 5 && continuous){
        logMessage += ' Incremental ran ' +  atomicState.incrementalRuns + ' times, and applied changes ' + atomicState.incrementalChanges + ' times.'
        atomicState.remove('incrementalRuns')
        atomicState.remove('incrementalChanges')
    }
    clearSchedule(true)        // Clear schedule from master table
    if(logMessage) putLog(778, 'trace', logMessage)
    putLog(779, 'info', '¬ runDailyStopSchedule ¬')
}

// Is unscheduled from runDailyStopSchedule
def runIncrementalSchedule(){
    putLog(784, 'debug', '^ runIncrementalSchedule')
    thisAppType = 'schedule'
        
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
        if(!activeEnvironment) putLog(803, 'debug', 'Schedule environment is not active, rescheduling incremental for ' + getTimeText(minimumFrequency) + '.')
        if(!anyOn) putLog(804, 'debug', 'No devices are on, rescheduling incremental for ' + getTimeText(minimumFrequency) + '.')
        return
    }
    
    setScheduleEvent(baseFrequency, '', 'runIncrementalSchedule', '', true)        // Reschedule
    
    if(!lastIncrementalActive) atomicState.lastIncrementalActive = true
    incrementalUpdate = false       // Tracks if any changes occured in this increment

    def elapsedMillis = parent.getTimeOfDayInMillis(now(), app.label) - ttime['start']['time']
    if(elapsedMillis < 0) elapsedMillis += parent.CONSTDayInMilli()
    def percentComplete = (elapsedMillis / ttime['total'])
    if(percentComplete > 1) percentComplete = 1
    def incrementalMap = buildAllLevelMaps('incremental', percentComplete)
    parent.mergeMapToTableMulti(settings['outputDevice'], 'incremental', incrementalMap, app.label)
    
    setLastActionTime()
    if(incrementalMap) parent.setDeviceMulti(settings['outputDevice'], 'time', app.id, app.label)
    
    if(getLogLevel() == 5) {
        if(incrementalMap) atomicState.incrementalChanges++
        if(incrementalMap) logMessage = 'Incremental schedule applying these settings ' + incrementalMap + ' to these devices ' + settings['outputDevice']
        if(!incrementalMap) logMessage = 'No incremental changes (' + settings['outputDevice'] + '.'
        putLog(827, 'debug', logMessage + ' Schedule has been running for ' + getTimeText(elapsedMillis) + ', and is ' + Math.round(percentComplete * 10000) / 100 + '% complete (' + getTimeText(ttime['total'] - elapsedMillis) + ' left). Rescheduling incremental for ' + getTimeText(baseFrequency) + '.')
    }
    putLog(829, 'debug', '¬ runIncrementalSchedule ¬')
}

def buildAllLevelMaps(startType, percentComplete = null){
    brightnessMap = getLevelMap(startType, 'brightness', percentComplete)
    hueMap = getLevelMap(startType, 'hue', percentComplete)
    saturationMap = getLevelMap(startType, 'saturation', percentComplete)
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
    clearScheduleDevicesFromTable(uninstall)
}

// Called from Incremental, so do not use ttime

def clearScheduleDevicesFromTable(uninstall = false){                        // Called from schedule start and stop, or else devices won't have changed
    // Time check prevents lights returning to default settings (and flickering)
    if(!uninstall && continuous) return
    putLog(920, 'debug', 'Removing scheduled settings from master device table.')
    settings['outputDevice'].each{singleDevice->
        parent.clearTableByDeviceAndAppId(singleDevice.id, 'schedule', app.id, app.label)
    }
}

def clearNonScheduleFromTable(singleDeviceId, settingsMap){
    if(settingsMap?.'brightness') parent.clearTableByDeviceAndType(singleDeviceId, 'nonSchedule', 'brightness', app.label)
    if(settingsMap?.'colorTemperature') parent.clearTableByDeviceAndType(singleDeviceId, 'nonSchedule', 'colorTemperature', app.label)
    if(settingsMap?.'hue') parent.clearTableByDeviceAndType(singleDeviceId, 'nonSchedule', 'hue', app.label)
    if(settingsMap?.'saturation') parent.clearTableByDeviceAndType(singleDeviceId, 'nonSchedule', 'saturation', app.label)
}

def getTimeText(timeMillis){
    if(timeMillis < 3000) return timeMillis.toString() + ' milliseconds'		// Less than 3 seconds, use millis
    if(timeMillis < 180000) return Math.round(timeMillis / 1000).toString() + ' seconds'	// Less than 3 minutes, use seconds
    if(timeMillis < 10800000) return Math.round(timeMillis / 60000).toString() + ' minutes'	// Less than 3 hours, use minutes
    return Math.round(timeMillis / 3600000).toString() + ' hours'	// Less than 3 hours, use minutes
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
    if(thisAppType == 'schedule') return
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

def displayLabel(text, width = 12){
    if(!text) return
    paragraph('<div style="background-color:#DCDCDC"><b>' + text + '</b></div>', width:width)
}

def displayMessage(infoText = '', warningText = '', errorText = '', noDisplayIcon = null, width=12){
    if(infoText) displayInfo(infoText, noDisplayIcon, width)
    if(warningText) displayWarning(warningText, noDisplayIcon, width)
    if(errorText) displayError(errorText, noDisplayIcon, width)
}

def displayInfo(text, noDisplayIcon = null, width=12){
    if(!text) return
    //tooltipName = 'tooltip' + tooltipNumber
    //tooltipComputedValueName = 'tooltipValue' + tooltipNumber
    //paragraph('<div onclick="var ' + tooltipName + ' = document.getElementById(\'' + tooltipName + '\'); var ' + tooltipComputedValueName + ' = window.getComputedStyle(' + tooltipName + '); if (' + tooltipComputedValueName + '.display === \'block\') { ' + tooltipName + '.style.display = \'none\'; } else { ' + tooltipName + '.style.display = \'block\'; ' + tooltipName + '.innerText = \'' + text + '\'; }">' + infoIcon + '</div><div id="' + tooltipName + '" style="display: none; background-color:AliceBlue"></div>', width:width)

    //tooltipNumber++
    if(noDisplayIcon) paragraph('<div style="background-color:AliceBlue">' + text + '</div>', width:width)
    if(!noDisplayIcon) paragraph('<div style="background-color:AliceBlue">' + infoIcon + ' ' + text + '</div>', width:width)
    text = ''
}

def displayWarning(text, noDisplayIcon = null, width=12){
    if(!text) return
    if(noDisplayIcon) paragraph('<div style="background-color:LemonChiffon">' + text + '</div>', width:width)
    if(!noDisplayIcon) paragraph('<div style="background-color:LemonChiffon">' + warningIcon  + ' ' + text + '</div>', width:width)
    warningMessage = ''
}

def displayError(text, noDisplayIcon = null, width=12){
    if(!text) return
    if(noDisplayIcon) paragraph('<div style="background-color:Bisque">' + text + '</div>', width:width)
    if(!noDisplayIcon) paragraph('<div style="background-color:Bisque">' + errorIcon  + ' ' + text + '</div>', width:width)
    errorMessage = ''
}

def highlightText(text, width=12){
    if(!text) return
    return '<div style="background-color:Wheat">' + text + '</div>'
}

def addFieldName(fieldTitle, fieldName){
    if(!fieldName) return fieldTitle
    if(getLogLevel() != 6) return fieldTitle
    return fieldTitle + ' [' + fieldName + ']'
}
                                     
def displayNameOption(){
    def complete = 'complete'
	if(!app.label) complete = 'incomplete'
    fieldTitle = fieldTitles()['name'][complete]
    if(complete == 'incomplete') fieldTitle = highlightText(fieldTitle)
    def labelWidth = 12
    def fieldWidth = 12
    if(complete == 'complete') labelWidth = 2
    if(complete == 'complete') fieldWidth = 10
    displayLabel(fieldTitle,labelWidth)
    label title: '', required: false, width: fieldWidth, submitOnChange:true
    if(complete == 'incomplete') displayInfo(messages()['name'][0])
}

def displayAdvancedOption(){
    if(thisAppType == 'pico' && !settings['inputDevice']) return
    if(thisAppType == 'pico' && !settings['customActionsSetup'] && !settings['advancedSetup']) return
    if(thisAppType == 'cube' && !settings['inputDevice']) return
    if(thisAppType == 'cube' && !settings['customActionsSetup'] && !settings['advancedSetup']) return
    if(thisAppType != 'sensor' && !settings['outputDevice']) return
    if(thisAppType == 'schedule'){
        if(!ttime['start']['valid']) return
        if(!ttime['stop']['valid']) return
    }
    if(anyErrors) return
    
    fieldName = 'advancedSetup'
    
    complete = 'complete'
	if(settings[fieldName]) complete = 'incomplete'
    fieldTitle = fieldTitles()[fieldName][complete]
    
    displayBoolField(fieldName, fieldTitle[0], fieldTitle[1], false)
}

def displayInputDeviceOption(){
    if(!app.label) return
    if(thisAppType == 'schedule') return
    if(thisAppType == 'sensor' && !sensorMapEntry) return
    
    def fieldName = 'inputDevice'
    def complete = 'complete'
	if(!settings[fieldName]) complete = 'incomplete'

    def fieldTitles = fieldTitles()[fieldName][complete]
    if(thisAppType == 'sensor'){
    	fieldTitle = fieldTitles[0]
        if(complete == 'complete' && settings[fieldName].size() > 1) fieldTitle = fieldTitles[3]
    }
    if(thisAppType == 'pico'){
    	fieldTitle = fieldTitles[1]
        if(complete == 'complete' && settings[fieldName].size() > 1) fieldTitle = fieldTitles[4]
    }
    if(thisAppType == 'cube'){
    	fieldTitle = fieldTitles[2]
        if(complete == 'complete' && settings[fieldName].size() > 1) fieldTitle = fieldTitles[5]
    }
    
    def messages = messages()[fieldName]
    if(thisAppType == 'pico' && complete == 'incomplete') displayInfo(messages[0])
    
    // Move to another function (return fieldOptions?)
    // This changes fieldName, must come after fieldTitle and messages are set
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
    
    capability = 'capability.pushableButton'
    if(thisAppType == 'sensor') capability = 'capability.' + sensorMapEntry.'capability'
    if(fieldOptions) displaySelectField(fieldName, fieldTitle, fieldOptions, true, true, 'inputDeviceFilter')
    if(!fieldOptions) displayDeviceSelectField(fieldName, fieldTitle, capability, true, 'inputDeviceFilter')
    
    if(thisAppType == 'pico' && complete == 'complete') displayInfo(messages[1])
}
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
def syncInputDeviceIds(deviceName){
    if(!deviceName) return
    idName = deviceName + 'Id'
    if(!settings[deviceName]){
        if(settings[idName]) app.removeSetting(idName)
        return
    }
    deviceIds = settings[deviceName].collect{it.id}
    if(deviceIds.toSet() != (settings[idName] ?: []).toSet()) app.updateSetting(idName, [type: 'enum', value: deviceIds])
}

def displayOutputDeviceOption(){
    if(thisAppType != 'schedule' && !inputDevice) return
    if(anyErrors) return
    
    def fieldName = 'outputDevice'
    
    def complete = 'complete'
	if(!settings[fieldName]) complete = 'incomplete'
    
    def fieldTitle = fieldTitles()[fieldName][complete][0]
    def message = ''
    if(thisAppType == 'sensor' && settings['inputDevice'].size() == 1) fieldTitle = fieldTitles()[fieldName][complete][1]
    if(thisAppType == 'sensor' && settings['inputDevice'].size() > 1) fieldTitle = fieldTitles()[fieldName][complete][2]
    if(thisAppType == 'sensor' && sensorMapEntry.'type' == 'bool') message = messages()[fieldName][0].replace('{start}',sensorMapEntry.'start').replace('{stop}',sensorMapEntry.'stop')

    capabilitiesType = 'switch'
    if(state['outputDeviceFilterValue'] == 1) capabilitiesType = 'switchLevel'
    if(state['outputDeviceFilterValue'] == 2) capabilitiesType = 'colorMode'
    
    displayInfo(message)                                                                                                                      
    displayDeviceSelectField(fieldName, fieldTitle, 'capability.' + capabilitiesType, true, 'outputDeviceFilter')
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
def displayScheduleSection(){
    if(thisAppType != 'schedule' && !inputDevice) return
    if(thisAppType != 'schedule' && !settings['advancedSetup']) return
    // if pico or cube, and !checkAnyDeviceSet, return
    
    def fieldName = 'schedule'
    
    def complete = 'complete'
	if(!settings['startTimeType'] || !settings['stopTimeType']) complete = 'incomplete'

    def hidden = true
    if(complete == 'incomplete') hidden = false
    if(!ttime['start']['valid']) hidden = false
    if(!ttime['stop']['valid']) hidden = false
    if(thisAppType != 'schedule' && settings['startTime'] && settings['startTime'] == settings['stopTime']) hidden = false
    
    def message = ''
    def error = ''
    if(thisAppType != 'schedule' && !settings['startTimeType'] && ttime['start']['valid'] && ttime['stop']['valid'] && 
       !settings['days']  && !settings['includeDates'] && !settings['excludeDates']) message = messages()[fieldName][0]
// Message 2 will wipe out message 1
    if(thisAppType == 'schedule' && ttime['start']['dateTime'] && ttime['stop']['dateTime'] && ttime['start']['dateTime'] > ttime['stop']['dateTime']) message = messages()[fieldName][1].replace('{hours}',Math.round((ttime['stop']['dateTime'] + parent.CONSTDayInMilli() - ttime['start']['dateTime']) / parent.CONSTHourInMilli()).toString())
    if(settings['days'] || settings['includeDates'] || settings['excludeDates']) message = messages()[fieldName][2]
    if(thisAppType != 'schedule' && settings['startTime'] && settings['startTime'] == settings['stopTime']) error = messages()[fieldName][3].replace('dateTime',Math.round((ttime['stop']['dateTime'] + parent.CONSTDayInMilli() - ttime['stop']['dateTime']) / parent.CONSTHourInMilli()).toString())
    
    if(thisAppType != 'schedule') section(){}
    sectionTitle = [getTimeSectionTitle(fieldName,'start'),getTimeSectionTitle(fieldName,'stop')].join('<br>')

    section(hideable: true, hidden: hidden, sectionTitle){
        displayInfo(error)
        if(thisAppType != 'schedule') displayInfo(message)
        displayTimeTypeOption('start')
        displayTimeOption('start')
        displaySunriseTypeOption('start')
        displaySunriseOffsetOption('start')
        displayTimeTypeOption('stop')
        displayTimeOption('stop')
        displaySunriseTypeOption('stop')
        displaySunriseOffsetOption('stop')
        if(thisAppType == 'schedule') displayInfo(message)
    }
    displayDaysAndDatesSection(thisAppType)
}
def getTimeSectionTitle(fieldName,startType){
    def sectionTitle = sectionTitles(startType)[fieldName]
    def time = settings[startType + 'Time']
    def timeType = settings[startType + 'TimeType']
    def sunType = settings[startType + 'TimeSunType']
    def offset = settings[startType + 'TimeSunOffset']
    
    if(!settings['startTimeType'] && !settings['stopTimeType']) return sectionTitle[0]	// Click to set
    if(settings['startTime'] && settings['stopTime'] && settings['startTime'] == settings['stopTime']) return sectionTitle[1]	// Always
    if(startType == 'stop' && timeType == 'none') return sectionTitle[2] 	// No end
    if(timeType == 'time'){
    	if(time) return sectionTitle[3].replace('{dateTime}',Date.parse("yyyy-MM-dd'T'HH:mm:ss", settings[startType + 'Time']).format('h:mm a', location.timeZone))		// At {time}
        return sectionTitle[4]		// At a specific time
    }
    if(timeType in ['sunrise','sunset']){
    	if(!sunType)  return sectionTitle[5]		// Based on sunrise/set
        if(sunType == 'at') return sectionTitle[6]	// At sunrise/set
        if(!offset) return sectionTitle[7]	//before/after sunrise/set
        if(!ttime[startType]['valid']) return sectionTitle[8]
        return sectionTitle[9].replace('{sunrise}', getSunriseTime(settings[startType + 'TimeType'], settings[startType + 'TimeSunOffset'], settings[startType + 'TimeSunType']))
    }
    return ''
}

def displayTimeTypeOption(startType){
    if(thisAppType == 'schedule' && startType == 'stop' && !ttime['start']['dateTime']) return
    if(thisAppType != 'schedule' && startType == 'stop' && !ttime['start']['valid']) return

    def fieldName = 'timeType'
    
    def complete = 'complete'
	if(!settings[startType + fieldName.capitalize()]) complete = 'incomplete'
    
    replaceText = startType
    //if(startType == 'stop') replaceText += 'p'
    def labelText = ''
    if(startType == 'start' && (!ttime['start']['valid'] || !settings['startTimeType'])) labelText = ''
    if(!ttime[startType]['valid']) labelText = fieldLabels()[fieldName][0].replace('{startType}',replaceText)

    def fieldTitle = fieldTitles(startType)[fieldName][complete][0]
    if(complete == 'incomplete' && startType == 'stop' && thisAppType == 'schedule') fieldTitle = fieldTitles(startType)[fieldName][complete][1]
    if(complete == 'incomplete' && startType == 'stop' && thisAppType != 'schedule') fieldTitle = fieldTitles(startType)[fieldName][complete][2]

   	def warning = ''
    def message = ''
    if(!ttime['start']['valid']) labelText = fieldLabels()[fieldName][1].replace('{startType}',startType)
    if(!validateSunriseMinutes(startType)) warning = messages(startType)[fieldName][0].replace('{hours}',Math.round(settings[startType + 'TimeSunOffset'] / 60).toString())
    
    if(startType == 'stop') replaceText += 'p'
    if(!settings['startTimeType']) message = messages(startType)[fieldName][1]
    
    fieldEnum = getTimeTypeEnumOptions(startType)
    fieldTitle = addFieldName(fieldTitle, startType + fieldName.capitalize())
    
    displayLabel(labelText)
    displayWarning(warning)
	input startType + fieldName.capitalize(), 'enum', title: fieldTitle, multiple: false, width: getTypeOptionWidth(startType), options: fieldEnum, submitOnChange:true
    displayInfo(message)
}
def getTimeTypeEnumOptions(startType){
    if(startType == 'start') return ['time':'Start at specific time', 'sunrise':'Sunrise (at, before or after)', 'sunset':'Sunset (at, before or after)']
    if(thisAppType == 'schedule') return ['none':'Don\'t stop', 'time':'Stop at specific time', 'sunrise':'Sunrise (at, before or after)', 'sunset':'Sunset (at, before or after)']
    return ['time':'Stop at specific time', 'sunrise':'Sunrise (at, before or after)', 'sunset':'Sunset (at, before or after)']

}

def displayTimeOption(startType){
    if(settings[startType + 'TimeType'] != 'time') return
    if(startType == 'stop' && settings['stopTimeType'] == 'none') return
    if(startType == 'stop' && !ttime['start']['valid']) return
    
    def fieldName = 'time'
    
    def complete = 'complete'
	if(!settings[startType + fieldName.capitalize()]) complete = 'incomplete'

    def fieldTitle = fieldTitles(startType)[fieldName][complete]
    fieldTitle = addFieldName(fieldTitle, startType + fieldName.capitalize())
    def message = ''
    if(!settings[startType + fieldName.capitalize()]) message = messages(startType)[fieldName]
    
    input startType + fieldName.capitalize(), 'time', title: fieldTitle, width: getTypeOptionWidth(startType), submitOnChange:true
    displayInfo(message)
}

def displaySunriseTypeOption(startType){
    if(!['sunrise','sunset'].contains(settings[startType + 'TimeType'])) return
    if(startType == 'stop' && !ttime['start']['valid']) return
    
    def fieldName = 'timeSunType'
    
    def complete = 'complete'
	if(!settings[startType + fieldName.capitalize()]) complete = 'incomplete'
    
    fieldEnum = ['at':'At ' + settings[startType + 'TimeType'], 'before':'Before ' + settings[startType + 'TimeType'], 'after':'After ' + settings[startType + 'TimeType']]
    def fieldTitle = fieldTitles(startType)[fieldName][complete]
    def message = messages(startType)[fieldName]
    if(complete == 'complete') {
        fieldTitle = fieldTitle.replace('{sunrise}',getSunriseTime(settings[startType + 'TimeType']))
        message = message.replace('{sunrise}',getSunriseTime(settings[startType + 'TimeType']))
    }
    fieldTitle = addFieldName(fieldTitle, startType + fieldName.capitalize())
    
    input startType + fieldName.capitalize(), 'enum', title: fieldTitle, multiple: false, width: getTypeOptionWidth(startType), options: fieldEnum, submitOnChange:true
    if(complete == 'incomplete') displayInfo(message)
}
// Need to add support for different "units" (seconds, minutes, hours)
def displaySunriseOffsetOption(startType){
    if(!['sunrise','sunset'].contains(settings[startType + 'TimeType'])) return
    if(startType == 'stop' && !ttime['start']['valid']) return
    if(!['before','after'].contains(settings[startType + 'TimeSunType'])) return
    
    def fieldName = 'timeSunOffset'
    
    def complete = 'complete'
	//if(!settings[startType + fieldName.capitalize()]) complete = 'incomplete'
    
    def fieldTitle = fieldTitles(startType)[fieldName][complete]
    fieldTitle = addFieldName(fieldTitle, startType + fieldName.capitalize())
    def message = messages(startType)[fieldName]
    
    input startType + fieldName.capitalize(), 'number', title: fieldTitle, width: getTypeOptionWidth(startType), submitOnChange:true
    if(!settings[startType + fieldName.capitalize()]) displayInfo(message)
    if(settings[startType + fieldName.capitalize()] && !validateSunriseMinutes(startType)) displayWarning(message)
}

def fieldTitles(startType = ''){
    def map = [:]
	map['name'] = [
        complete:thisAppType.capitalize() + ' name:',
        incomplete:'Set name for this ' + thisAppType + ' setup:'
        ]
    map['advancedSetup'] = [
            complete:['Keeping it simple.',
                      'Click to show advanced setup.'],
            incomplete:['Showing advanced setup.',
                        '']
            ]
    map['inputDevice'] = [
        complete:['Sensor', 'Pico controller', 'MagicCube', 
                  'Sensors', 'Pico controllers', 'MagicCubes'],
        incomplete:['Select sensor(s) to setup:',
                    'Select button device(s) to setup:',
                    'Select MagicCube(s) to setup:']
        ]
    map['outputDevice'] = [
        complete:['Device to control:','Devices to control:'],
        incomplete:['Select all device(s) to control with the ' + thisAppType + ':',
                    'Select all device(s) to control with the sensor:',
                    'Select all device(s) to control with the sensors:']
        ]
// options should be 'Start/Stop', and nothing else?
    map['timeType'] = [
        complete:[startType.capitalize() + ' time:'],
        incomplete:[startType.capitalize() + ' time?',
                    startType.capitalize() + ' time? (Select "Don\'t stop" for none)',
                    startType.capitalize() + ' time? (Required with Start time.)']
        ]
// timeType options should be in time
    map['time'] = [
        complete:startType.capitalize() + ' time:',
        incomplete:startType.capitalize() + ' time:'
        ]
    map['timeSunType'] = [
        complete:'At, before or after ' + settings[startType + 'TimeType'] + ' ({sunrise})',
        incomplete:'At, before or after ' + settings[startType + 'TimeType'] + ' ({sunrise})'
        ]
    map['timeSunOffset'] = [
        complete:'Minutes ' + settings[startType + 'TimeSunType'] + ' ' + settings[startType + 'TimeType'] + ':',
        Incomplete:'Minutes ' + settings[startType + 'TimeSunType'] + ' ' + settings[startType + 'TimeType'] + ':'
    	]
    return map
}
def fieldLabels(){
    def map = [:]
    map['timeType'] = [
        'Schedule {startType}', 
        'Schedule {startType}ing time'
        ]
    return map
}

def sectionTitles(startType = ''){
    def map = [:]
    def startTypeText = startType.capitalize()
    if(startType == 'stop') startTypeText += 'p'
    def setTime = ''
    def timeType = ''
    def sunType = ''
    def offset = ''
    if(settings[startType + 'Time']) setTime = settings[startType + 'Time']
    if(settings[startType + 'TimeType']) timeType = settings[startType + 'TimeType']
    if(settings[startType + 'TimeSunType']) sunType = settings[startType + 'TimeSunType']
    if(settings[startType + 'TimeSunOffset']) offset = settings[startType + 'TimeSunOffset']
    map['schedule'] = []
    map['schedule'] = ['Click to set with schedule (Optional)',
                       '<b>Always</b>',
                       '<b>No end</b>',
                       '<b>' + startTypeText + 'ing: At {dateTime}</b>',
                       '<b>' + startTypeText + 'ing: At a specific time</b>',
                       '<b>Based on ' + timeType + '</b>',
                       '<b>' + startTypeText + 'ing: At ' + sunType + '</b>',
                       '<b>' + startTypeText + 'ing: ' + sunType.capitalize() + ' ' + timeType + '</b>',
                       '<b>' + startTypeText + 'ing: ' + offset + ' minutes ' + sunType + ' ' + timeType + '</b>',
                       '<b>' + startTypeText + 'ing: ' + offset + ' minutes ' + sunType + ' ' + timeType + ' ({sunrise})</b>']
    return map
}
def messages(startType = ''){
    def map = [:]
	map['name'] = [
            'Name this ' + thisAppType + ' setup. Each ' + thisAppType + ' setup must have a unique name.'
            ]
    map['inputDevice'] = ['Select which Lutron Caseta(s) and/or Pico(s) to control. You can select multiple devices, but all should have the same number of buttons.',
                          'If you don\'t see the device you want, make sure you have it selected in the Master app.']
    map['outputDevice'] = ['Note the sensor routine starts with "{start}" and stops with "{stop}". It will only run if the prior instance has stopped.',
                      'Select all device(s) to control with the sensor:',
                           'Select all device(s) to control with the sensors:']
    map['schedule'] = ['This will limit when this ' + thisAppType + ' is active. You can create another ' + thisAppType + ' "app" to do something else for opposite times/days.',
                      'Stop time is before start time, which is perfectly fine, but stop time will be assumed to be the next day (i.e. the duration of this schedule will be approximately {hours} hours).',
                      'Every schedule that starts will stop, even if the stop day falls on a day not permitted. For instance, if scheduled for only Mondays and the stop time falls on the next day, stop actions/levels will still be set.',
                      'You can\'t have the same time to start and stop.']
    map['timeType'] = ['Time ' + settings[startType + 'TimeSunType'] + ' ' + settings[startType + 'TimeType'] + ' is {hours} hours. That\'s probably wrong.',
                      'Select whether to enter a specific time, or have start time based on sunrise and sunset for the Hubitat location. Required.']
    map['time'] = 'Enter the time to ' + startType + ' the schedule in "hh:mm AM/PM" format. Midnight is "am", and noon is "pm". Required.'
    map['timeSunType'] = 'Select whether scheduling starts exactly at ' + settings[startType + 'TimeType'] + ' (currently {sunrise}). To allow entering minutes prior to or after ' + settings[startType + 'TimeType'] + ', select "Before ' + settings[startType + 'TimeType'] + '" or "After ' + settings[startType + 'TimeType'] + '". Required.'
    map['timeSunOffset'] = 'Enter the number of minutes ' + settings[startType + 'TimeSunType'] + ' ' + settings[startType + 'TimeType'] + ' for schedule to ' + startType + '. Required.'
    return map
}

def displayIfModeOption(){
    if(thisAppType != 'schedule' && !inputDevice) return        // schedule has no input device
    if(!settings['outputDevice']) return
    if(!settings['advancedSetup']) return
    if(!ttime['start']['valid']) return
    if(!ttime['stop']['valid']) return
    if(thisAppType in ['pico','cube'] && !checkAnyDeviceSet()) return
    if(anyErrors) return
    if(thisAppType == 'sensor' && sensorCount == 0) return        // Need to add 'anyErrors' to sensors
    
    fieldName = 'ifMode'
    sectionTitle = 'Click to select with what Mode (Optional)'
    if(settings[fieldName]) sectionTitle = '<b>Only with Mode: ' + settings[fieldName] + '</b>'

    section(hideable: true, hidden: true, sectionTitle){
        displayIfModeFieldComplete(fieldName)
        displayIfModeFieldIncomplete(fieldName)
    }
}
def displayIfModeFieldComplete(fieldName){
    if(!settings[fieldName]) return
    fieldTitle = 'Only with Mode:'
    displayModeSelectField(fieldName, fieldTitle, true, false)
}
def displayIfModeFieldIncomplete(fieldName){
    if(settings[fieldName]) return
    displayInfo('This will limit the ' + thisAppType + ' from being active to only when Hubitat\'s Mode is as selected. If the Mode changes while the ' + thisAppType + ' is running, the ' + thisAppType + ' will inactivate. You can create another ' + thisAppType + ' "app" to do something else for other Modes.')
    fieldTitle = 'Only when the Mode is:'
    displayModeSelectField(fieldName, fieldTitle, true, false)
}

def displayPeopleOption(){
// Use devices selected in Master app
// Add check for if no presense devices
    if(thisAppType != 'schedule' && !inputDevice) return        // schedule has no input device
    if(!settings['outputDevice']) return
    if(!settings['advancedSetup']) return
    if(!ttime['start']['valid']) return
    if(!ttime['stop']['valid']) return
    if(thisAppType in ['pico','cube'] && !checkAnyDeviceSet()) return
    if(anyErrors) return
    if(thisAppType == 'sensor' && sensorCount == 0) return        // Need to add 'anyErrors' to sensors

    List peopleList1=[]
    settings['ifPersonHome'].each{
        peopleList1.add(it)
    }
    withPeople = peopleList1.join(', ')
 
    List peopleList2 = []
    settings['ifPersonNotHome'].each{
        peopleList2.add(it)
    }
    withoutPeople = peopleList2.join(', ')
    
    hidden = true
    peopleError = compareDeviceLists(settings['ifPersonHome'], settings['ifPersonNotHome'])
    if(peopleError) hidden = false
    
    def sectionTitle = ''
    if(!settings['ifPersonHome'] && !settings['ifPersonNotHome']) sectionTitle = 'Click to select with people (Optional)'
    if(settings['ifPersonHome']) sectionTitle = '<b>Only if home: ' + withPeople + '</b>'
    if(settings['ifPersonHome'] && settings['ifPersonNotHome']) sectionTitle += '<br>'
    if(settings['ifPersonNotHome']) sectionTitle += '<b>Only if away: ' + withoutPeople + '</b>'

    section(hideable: true, hidden: hidden, sectionTitle){
        if(peopleError) displayError('You can\'t include and exclude the same person.')
        fieldName = 'ifPersonHome'
        displayIfPersonHomeComplete(fieldName, 'capability.presenceSensor')
        displayIfPersonHomeIncomplete(fieldName, 'capability.presenceSensor')
        fieldName = 'ifPersonNotHome'
        displayIfPersonNotHomeComplete(fieldName, 'capability.presenceSensor')
        displayIfPersonNotHomeIncomplete(fieldName, 'capability.presenceSensor')
        if(thisAppType == 'schedule') displayInfo('Schedules will resume/pause based on people present/away. If requirements are met at start time, any stop actions/levels will be applied.')
    }
}
def displayIfPersonHomeComplete(fieldName, fieldCapability){
    if(!settings[fieldName]) return
    fieldTitle = 'Only if home:'
    displayDeviceSelectField(fieldName, fieldTitle, fieldCapability, true)
}
def displayIfPersonHomeIncomplete(fieldName, fieldCapability){
    if(settings[fieldName]) return
    if(!settings['ifPersonNotHome']) displayInfo('This will limit the ' + thisAppType + ' from being active to only when those selected are home and/or away. They can be combined (as if Person A is home AND Person B is away). You can create another ' + thisAppType + ' "app" to do something else for the opposite.')
    fieldTitle = 'Only if any of these people are home (Optional)'
    displayDeviceSelectField(fieldName, fieldTitle, fieldCapability, true)
}
def displayIfPersonNotHomeComplete(fieldName, fieldCapability){
    if(!settings[fieldName]) return
    fieldTitle = 'Only if away:'
    displayDeviceSelectField(fieldName, fieldTitle, fieldCapability, true)
}
def displayIfPersonNotHomeIncomplete(fieldName, fieldCapability){
    if(settings[fieldName]) return
    fieldTitle = 'Only if all of these people are not home (Optional)'
    displayDeviceSelectField(fieldName, fieldTitle, fieldCapability, true)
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
    
    // Returns next start time, or prior?
    // Probably should be next, and with resume, we deal with it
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

                                     
def getTypeOptionWidth(startType){
    if(!settings[startType + 'TimeType']) return 12
    if(startType == 'stop' && settings[startType + 'TimeType'] == 'none') return 12
    if(settings[startType + 'TimeSunType'] && settings[startType + 'TimeSunType'] != 'at') return 4
    return 6
}

def getSunriseTime(startType, sunOffset = 0, sunriseType = 'at'){
    if(startType == 'sunrise' && sunriseType == 'before' && sunOffset) return new Date(parent.getSunrise((sunOffset * -1), app.label)).format('hh:mm a', location.timeZone)
    if(startType == 'sunrise' && sunriseType == 'after' && sunOffset) return new Date(parent.getSunrise(sunOffset, app.label)).format('hh:mm a', location.timeZone)
    if(startType == 'sunset' && sunriseType == 'before' && sunOffset) return new Date(parent.getSunset((sunOffset * -1), app.label)).format('hh:mm a', location.timeZone)
    if(startType == 'sunset' && sunriseType == 'after' && sunOffset) return new Date(parent.getSunset(sunOffset, app.label)).format('hh:mm a', location.timeZone)
    if(startType == 'sunrise' && sunriseType == 'at') return new Date(parent.getSunrise(0, app.label)).format('hh:mm a', location.timeZone)
    if(startType == 'sunset' && sunriseType == 'at') return new Date(parent.getSunset(0, app.label)).format('hh:mm a', location.timeZone)  
}

def displayDaysAndDatesSection(thisAppType){
    if(thisAppType != 'schedule' && !inputDevice) return        // schedule has no input device
    if(!settings['outputDevice']) return
    if(!settings['startTimeType']) return
    if(!ttime['start']['valid']) return
    if(!ttime['stop']['valid']) return
    if(!settings['advancedSetup'] && !settings['days'] && !settings['includeDates'] && !settings['excludeDates']) return
    hidden = true
    
    processDates(true)
	message = parent.getDateProcessingErrors(app.label)
    if(message) hidden = false

    sectionTitle = '<b>Days/Dates:'
    if(!settings['days'] && !settings['includeDates'] && !settings['excludeDates']) sectionTitle = 'Click to set days/dates (optional)'
    List dayList=[]
    settings['days'].each{
        dayList.add(it)
    }
    dayText = dayList.join(', ')
    if(settings['days']) sectionTitle += ' ' + dayText
    if(settings['includeDates']) sectionTitle += ' +[included dates]'
    if(settings['excludeDates']) sectionTitle += ' +[excluded dates]'
    if(settings['days'] || settings['includeDates'] || settings['excludeDates']) sectionTitle += '</b>'
    if((!settings['days'] || !settings['includeDates'] || !settings['excludeDates']) && (settings['days'] || settings['includeDates'] || settings['excludeDates'])) sectionTitle += moreOptions
    section(hideable: true, hidden: hidden, sectionTitle){
        if(message) displayWarning(message)
        displayDaysOption()
        displayDatesOptions(thisAppType)
    }
}

def displayDaysOption(){
    if(thisAppType == 'schedule' && !settings['startTimeType']) return
    if(!ttime['start']['valid']) return
    if(!ttime['stop']['valid']) return

    fieldName = 'days'
    if(!settings['advancedSetup'] && !settings[fieldName]) return
    fieldTitle = 'On these days (Optional; defaults to all days):'
    if(!settings[fieldName]) fieldTitle = 'On which days (Optional; defaults to all days)?'
    options = ['Monday': 'Monday', 'Tuesday': 'Tuesday', 'Wednesday': 'Wednesday', 'Thursday': 'Thursday', 'Friday': 'Friday', 'Saturday': 'Saturday', 'Sunday': 'Sunday']
    displaySelectField(fieldName, fieldTitle, options, true, false)
}

def displayDatesOptions(thisAppType){
    displayIncludeDates()
    displayExcludeDates(thisAppType)
}

def displayIncludeDates(){
    if(!settings['advancedSetup'] && !settings['includeDates']) return
    displayWarning(parent.getDateProcessingErrors(app.label))
    fieldName = 'includeDates'
    fieldTitle = 'Only on dates:'
// This needs to be actual start time, or else just 'at start
    if(thisAppType == 'schedule') fieldTitle = 'Dates on which to run ("include") with start time type ' + settings['startTimeType'] + ':'
    fieldTitle = addFieldName(fieldTitle, fieldName)
    input fieldName, "textarea", title: fieldTitle, submitOnChange:true
}

def displayTextField(fieldName, fieldTitle, fieldType, required = true){
    width = 10
    if(!settings[fieldName]) width = 12
    fieldTitle = addFieldName(fieldTitle, fieldName)
    if(settings[fieldName]) displayLabel(fieldTitle,2)
    if(required && !settings[fieldName]) displayLabel(highlightText(fieldTitle))
    if(!required && !settings[fieldName]) displayLabel(fieldTitle)
    input name: fieldName, type: fieldType, title: '', width:width, submitOnChange:true
}
def displayBoolField(fieldName, fieldTitleTrue, fieldTitleFalse, required = true, defaultValue = false){
    if(!fieldTitleTrue) fieldTitleTrue = ''
    if(!fieldTitleFalse) fieldTitleFalse = ''
    if(required && fieldTitleTrue) fieldTitleTrue = highlightText(fieldTitleTrue)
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
    if(settings[fieldName]) displayLabel(fieldTitle,2)
    if(required && !settings[fieldName]) displayLabel(highlightText(fieldTitle))
    if(!required && !settings[fieldName]) displayLabel(fieldTitle)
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
    if(settings[fieldName]) displayLabel(fieldTitle,2)
    if(required && !settings[fieldName]) displayLabel(highlightText(fieldTitle))
    if(!required && !settings[fieldName]) displayLabel(fieldTitle)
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
    
    if(!atomicState.includeDates?."${currentYear}") processDates()        // If a new year
    if(!atomicState?.includeDates) return true 
    
    if(atomicState.includeDates."${currentYear}".contains(new Date(now()).format('D', location.timeZone).toInteger())) return true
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
def setEnvironmentActive(){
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

    if(!settings['stopTimeType']) return

    ttime['stop'] = [:]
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
    putLog(2034, 'trace', 'Scheduled updating days, include dates and/or exclude dates for next year: ' + nextYearTimestamp)
}

// This needs to be removed and put in "common" functions
// parent call and call back to child is too much to do just this 
def setScheduleEvent(timeMillis = 0, timeValue = '', functionName, parameters, overwrite = false){
    // noPerformDisableCheck is reversed, so that null does not equal False
    // true = not check, False = check
    if(!timeMillis && !timeValue) {
        putLog(2043, 'error', 'Failed to set schedule for ' + functionName + '.)')
        return
    }
    if(!parameters) parameters = ''
    if(timeMillis && timeMillis < 0) {
        putLog(2048, 'warn', 'setScheduleEvent given negative timeMillis (' + functionName + ' timeMillis = ' + timeMillis + ')')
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

def displayExcludeDates(thisAppType){
    fieldName = 'excludeDates'
    if(!settings['advancedSetup'] && !settings[fieldName]) return
    fieldTitle = 'Not on dates:'
    if(thisAppType == 'schedule') fieldTitle = 'Dates on which to <u>not</u> run ("exclude"):'
    fieldTitle = addFieldName(fieldTitle, fieldName)
    input fieldName, "textarea", title: fieldTitle, submitOnChange:true
    
    currentYear = parent.getCurrentYear(location.timeZone)
    christmasMondayYear = getNextYearWithMondayChristmas(currentYear)
    infoTip = 'Enter which date(s) to allow or restrict this ' + thisAppType + ' routine. "Only on dates" are when this ' + thisAppType + ' will work. \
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

    displayInfo(infoTip)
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

//lineNumber should be a number, but can be text
//message is the log message, and is not required
//type is the log type: error, warn, info, debug, or trace, not required; defaults to trace
def putLog(lineNumber, type = 'debug', message = null){
    if(!checkLog(type)) return
    return parent.putLog(lineNumber, type, message, app.label, getLogLevel(), true)
}
