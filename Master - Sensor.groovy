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
*  Name: Master - Sensor
*  Source: https://github.com/roguetech2/hubitat/edit/master/Master%20-%20Sensor.groovy
*  Version: 0.4.4.1
*
***********************************************************************************************************************/

// TO-DO: Allow showing/hiding info tips. Add a button showing where info tips are at. onClick, set a settings variable to show. Use a div span in the tip. On save, remove the settings variables.
// Should all settings['inputDevice'] be made inputDevice, and settings['comparisonDevice'], because Hubitat is retarded and doesn't update the settings variable with app.updateSettings?

definition(
    name: "Master - Sensor",
    namespace: "master",
    author: "roguetech",
    description: "Sensors",
    parent: "master:Master",
    category: "Convenience",
    importUrl: "https://raw.githubusercontent.com/roguetech2/hubitat/master/Master%20-%20Sensor.groovy",
    iconUrl: "http://cdn.device-icons.smartthings.com/Weather/weather12-icn@2x.png",
    iconX2Url: "http://cdn.device-icons.smartthings.com/Weather/weather12-icn@2x.png"
)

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

setUILinks()

preferences {
    if(!settings) settings = [:]
    thisAppType = 'sensor'
    thisDescription = 'sensor'
    thisDescriptionPlural = 'sensors'
    anyErrors = false
    //tooltipNumber = 0
    if(!app.label) install = false

    ttime = [:]		//Complete is all fields entered, valid is complete with all fields valid, time is actual time
    ttime['start'] = [:]
    ttime['stop'] = [:]
    ttime['start']['dateTime'] = getBaseTime('start')
    ttime['start']['valid'] = checkTimeValid('start')
    ttime['stop']['dateTime'] = getBaseTime('stop')
    ttime['stop']['valid'] = checkTimeValid('stop')

    install = formComplete()
    
    page(name: "setup", install: install, uninstall: true) {
        if(!app.label){
            section(){
                displayNameOption()
            }
        }
        if(app.label){
            if(settings['relativeMinutes'] == 0) app.removeSetting('relativeMinutes')
            if(settings['direction'] == null) app.updateSetting('direction', [type: 'bool', value: 'true'])
            
            allDeviceOptions = parent.getDeviceList()
            inputDeviceTypeList = getAvailableCapabilitiesList()
            inputDeviceOptions = inputDeviceOptionProcessParentDeviceList(settings['inputDeviceType'])
            sensorCount = getSensorCount()        // Should be above formComplete, for sensorCount == 0
            sensorAverage = getInputDeviceSensorAverage(sensorCount)
            inputPlural = 'sensor(s)'		// plurals only used for displayLevelDeltaOption
            if(settings['inputDevice']?.size() == 1) inputPlural = 'sensor'
            if(settings['inputDevice']?.size() > 1) inputPlural = 'sensors'
            outputPlural = 'sensor(s)'
            if(settings['outputDevice']?.size() == 1) outputPlural = 'device'
            if(settings['outputDevice']?.size() > 1) outputPlural = 'devices'
            forwardDirection = getDirectionForward()    // over or under
            reverseDirection = getDirectionReverse()
            forwardDirection2 = getDirectionForward2()    // increase or decrease
            reverseDirection2 = getDirectionReverse2()
            startText = getStartText()
            stopText = getStopText()
            section(){
                displayNameOption()
                displayAdvancedOption()
                displayInputDeviceTypeOption()
                displaySensorInputDeviceOption()        // Not shared function
                displayOutputDeviceOption()
            }
            displayThresholdOption()
            displayLevelDeltaOption()
            displayComparisonOption()
            displayRunTimeOption()
            displayMultipleConditions()
            displayScheduleSection()
            displayPeopleOption()
            displayIfModeOption()
            section(){}
            displayActionOption()
            displayDelayOption()
            setLightOptions()
            displayChangeModeOption()
            //displayAlertOptions()
        }
    }
}

def formComplete(){
    sensorsMap = buildSensorMap()
    sensorMapEntry = getSensorsMapEntry(sensorsMap)
    if(!app.label) return false
    if(!settings['inputDeviceType']) return false
    if(!settings['inputDevice']) return false
    if(!settings['outputDevice']) return false
  //  if(settings['startDelay'] && settings['stopDelay'] && settings['startDelay'] > settings['stopDelay']) return false
    if(getThresholdOptionErrors('levelThreshold')) return false
    if(getLevelDeltaOptionErrors('levelDelta')) return false

    if(settings['comparisonDevice'] && !settings['levelComparison']) return false
    if(!settings['comparisonDevice'] && settings['levelComparison']) return false
    if(getMinutesError(settings['relativeMinutes'])) return false
    if(getRunTimeMaximumError('runTimeMinimum')) return false
    if(getRunTimeMaximumError('runTimeMaximum')) return false
    if(getParent() && !parent.validateLevels(settings['startBrightnessLevel'], 'brightness')) return false
    if(getParent() && !parent.validateLevels(settings['stopBrightnessLevel'], 'brightness')) return false
    if(getParent() && !parent.validateLevels(settings['startColorTemperatureLevel'], 'colorTemperature')) return false
    if(getParent() && !parent.validateLevels(settings['stopColorTemperatureLevel'], 'colorTemperature')) return false
    if(getParent() && !parent.validateLevels(settings['startSaturationLevel'], 'saturation')) return false
    if(getParent() && !parent.validateLevels(settings['stopSaturationLevel'], 'saturation')) return false
    if(getParent() && !parent.validateLevels(settings['startHueLevel'], 'hue')) return false
    if(getParent() && !parent.validateLevels(settings['stopHueLevel'], 'hue')) return false
    if(startTimeType == 'time' && !startTime) return false
    if(stopTimeType == 'time' && !stopTime) return false
    if((startTimeType == 'sunrise' || startTimeType == 'sunset') && !startTimeSunType) return false
    if((stopTimeType == 'sunrise' || stopTimeType == 'sunset') && !stopTimeSunType) return false
    if((startTimeSunType == 'before' || startTimeSunType == 'after') && !startTimeSunOffset) return false
    if((stopTimeSunType == 'before' || stopTimeSunType == 'after') && !stopTimeSunOffset) return false
    if(compareDeviceLists(settings['ifPersonHome'], settings['ifPersonNotHome'])) return false
    return true
}

def clearSettings(){
    if(settings['levelDelta'] == 0) app.removeSetting('levelDelta')
    if(settings['stopDelay'] == 0) app.removeSetting('stopDelay')
    if(settings['relativeMinutes'] == 0) app.removeSetting('relativeMinutes')
    if(settings['runTimeMinimum'] == 0) app.removeSetting('runTimeMinimum')
    if(settings['runTimeMaximum'] == 0) app.removeSetting('runTimeMaximum')
}
def displayInputDeviceTypeOption(){
    if(state['inputDeviceTypeFilterValue'] == null && allDeviceOptions) state.'inputDeviceTypeFilterValue' = true
    fieldName = 'inputDeviceType'
    displayInputDeviceTypeOptionComplete(fieldName, inputDeviceTypeList)
    displayInputDeviceTypeOptionIncomplete(fieldName, inputDeviceTypeList)
}
def displayInputDeviceTypeOptionComplete(fieldName, inputDeviceTypeList){
    if(!settings[fieldName]) return
    fieldTitle = 'Sensor type:'
    if(allDeviceOptions) displaySelectField(fieldName, fieldTitle, inputDeviceTypeList, false, true, 'inputDeviceTypeButton')
    if(!allDeviceOptions) displaySelectField(fieldName, fieldTitle, inputDeviceTypeList, false, true)
    if(!sensorMapEntry) displayError('Something went wrong finding the select sensor type - ' + settings[fieldName] + ' in the supported list.')
}
def displayInputDeviceTypeOptionIncomplete(fieldName, inputDeviceTypeList){
    if(settings[fieldName]) return
    
    if(!inputDeviceTypeList){
        state.'inputDeviceTypeFilterValue' = false
        inputDeviceTypeList = getAvailableCapabilitiesList()
        displayWarning('No sensor types available with filtering. Filtering disabled.')
    }
    fieldTitle = 'Select which type of sensor:'
    if(allDeviceOptions) displaySelectField(fieldName, fieldTitle, inputDeviceTypeList, false, true, 'inputDeviceTypeButton')
    if(!allDeviceOptions) displaySelectField(fieldName, fieldTitle, inputDeviceTypeList, false, true)
    if(!state['inputDeviceTypeFilterValue'] && settings['advancedSetup']) infoMessage = 'All supported sensor types listed.'
    if(!state['inputDeviceTypeFilterValue'] && !settings['advancedSetup']) infoMessage = 'Show Advanced Options for more options.'
    if(state['inputDeviceTypeFilterValue'] && !settings['advancedSetup']) infoMessage = 'Show Advanced Options for more options. Filtering to only show capabilities of devices on your system, of those selected in Master app.'
    if(state['inputDeviceTypeFilterValue'] && settings['advancedSetup']) infoMessage = 'Filtering to only show capabilities of devices on your system, of those selected in Master app.'
    if(!allDeviceOptions && !settings['advancedSetup']) infoMessage = 'Show Advanced Options for more options.'
    if(!allDeviceOptions && settings['advancedSetup']) infoMessage = ''
    displayInfo(infoMessage)
}

def inputDeviceOptionProcessParentDeviceListMatch(singleDevice){
    if(singleDevice.hasCapability(settings['inputDeviceType'].capitalize())) return true
}

def displaySensorInputDeviceOption(){
    if(!sensorMapEntry) return
    fieldName = 'inputDevice'
    if(settings[fieldName]){
        settings[fieldName].each{singleDevice->
            if(!checkDeviceAbility(singleDevice)) {
                displayWarning(getDeviceName(singleDevice) + ' does not have any ' + sensorMapEntry.'name' + ' reading.')
            }
        }
    }
    
    displaySensorInputDeviceOptionComplete(fieldName)
    displaySensorInputDeviceOptionIncomplete(fieldName)
}
def displaySensorInputDeviceOptionComplete(fieldName){
    if(!settings[fieldName]) return
    displayInputDeviceOption()
    if(sensorCount == 1) helpTip = sensorMapEntry.'name' + ' is currently ' + sensorAverage + sensorMapEntry.'unitType' + '.'
    
    if(sensorCount > 1 && sensorMapEntry.'type' == 'bool') displayInfo('Any one sensor will start/stop routine.')
    if(sensorCount > 1 && sensorMapEntry.'type' != 'bool') {
// if averageButtonValue
        if(!settings['advancedSetup'] && !state['averageButtonValue']) helpTip = 'Average (of ' + sensorCount + ' devices) is currently ' + sensorAverage + sensorMapEntry.'unitType' + '.'
        if(settings['advancedSetup'] && !state['averageButtonValue']) helpTip = 'Using average (currently ' + sensorAverage + sensorMapEntry.'unitType' + ') of ' + sensorCount + ' devices.'
        if(settings['advancedSetup'] || state['averageButtonValue']){
            displayFilterButton('averageButton')
// Should stopping routine be limited to the same sensor that started it??
            if(state['averageButtonValue']) helpTip = 'Any one sensor can start or stop the routine (current average is ' + sensorAverage + sensorMapEntry.'unitType' + ').'
       
            displayInfo(helpTip, false,11)
        }
        if(!settings['advancedSetup'] && !state['averageButtonValue']) displayInfo(helpTip)
    }
}
def displaySensorInputDeviceOptionIncomplete(fieldName){
    if(settings[fieldName]) return
    displayInputDeviceOption()
    if(settings['advancedSetup']) displayInfo('Select all sensor devices to be used (including any you may want to use as a comparison device).')
    if(!settings['advancedSetup']) displayInfo('Select all sensor devices to be used. Multiple sensors will be averaged together by default.')
}

// Move delay to it's own section, to apply to everything (Mode, notifications, etc.)
// Needs to be advanced option
def displayDelayOption(){
    if(!settings['inputDeviceType']) return
    if(!inputDevice) return        // Can't be settings because... Hubitat is retarded and doesn't update the settings variable with app.updateSettings
    if(!settings['outputDevice']) return
    if(!settings['advancedSetup'] && !settings['startDelay'] && !settings['stopDelay']) return
    if(!sensorMapEntry) return
    if(sensorCount == 0) return

    hidden = true
    if(settings['startDelay'] == settings['stopDelay'] && (settings['startDelay'] || settings['stopDelay'])) hidden = false
    if(settings['startDelay'] > settings['stopDelay']) hidden = false
    sectionTitle = 'Click to set start and stop delay time</b> (Optional)'
    if(settings['stopDelay']) sectionTitle = ''
    if(settings['startDelay']) sectionTitle = '<b>Wait ' + settings['startDelay'] + ' minutes to ' + getPlainAction(settings['startAction']) + '</b>'
    if(settings['startDelay'] && settings['stopDelay']) sectionTitle += '\n'
    if(settings['stopDelay'])  sectionTitle += '<b>Wait ' + settings['stopDelay'] + ' minutes to ' + getPlainAction(settings['stopAction']) + '</b>'

    if(settings['startDelay'] && !settings['stopDelay']) sectionTitle += moreOptions
    if(!settings['startDelay'] && settings['stopDelay']) sectionTitle += moreOptions
    section(hideable: true, hidden: hidden, sectionTitle){
        if(settings['startDelay'] || settings['stopDelay']){
            if(settings['startDelay'] == settings['stopDelay']) displayWarning('Since start and stop delay times are the same, the stop delay time will automatically be delayed a fraction of a second to ensure stop occurs after start.')
            warningText = 'Having a stop delay shorter than the start delay may result in unpredicatable results, including a stop action preceding the start action, or a stop action occuring without any start action.'
            if((settings['startDelay'] && settings['stopDelay']) && settings['startDelay'] > settings['stopDelay']) displayWarning(warningText)
            if(settings['startDelay'] && !settings['stopDelay']) displayWarning(warningText)
            warningText = ''
        }
        displayActionDelayOptionFields('start')
        displayActionDelayOptionFields('stop')
    }
}

def displayActionDelayOptionFields(type){
    fieldName = type + 'Delay'
    displayActionDelayOptionCompleted(fieldName, type)
    displayActionDelayOptionIncompleted(fieldName, type)

}
def displayActionDelayOptionCompleted(fieldName, type){
    if(!settings[fieldName]) return
    fieldTitle = type.capitalize() + ' delay minutes:'
    displayError(getMinutesError(settings[fieldName]))
    if(type == 'start' && settings['runTimeMinimum']) {
        if(settings[fieldName] < settings['runTimeMinimum']) displayWarning('Minimum run time begins with the start trigger, so should include the start delay.')
    }
    if(settings['runTimeMaximum'] && settings[fieldName] >= settings['runTimeMaximum']) displayWarning('The start action will never occur, because the delay time exceeds the maximum runtime (' + settings['runTimeMaximum'] + ' minutes).')
    displayTextField(fieldName, fieldTitle, 'number', false)
}
def displayActionDelayOptionIncompleted(fieldName, type){
    if(settings[fieldName]) return
    helpTip = ''
    if(type == 'start') helpTip = 'Applies to all actions (Mode, notifications, etc.).'
    displayInfo(helpTip)
    fieldTitle = 'Wait time in minutes before performing ' + type + ' actions: (Optional)'
    displayTextField(fieldName, fieldTitle, 'number', false)
    if(type == 'stop' && settings['startDelay']) {
        activationText = ''
        if(sensorMapEntry.'type' == 'bool') activationText = '(' + sensorMapEntry.'start' + ')'
        helpTip = 'Note that if the sensor status changes within the delay period, the start/stop action will be ignored (that is, if after starting, the sensor routines toggles back to stop within the start delay period, the delayed start action would be cancelled).'
        displayInfo(helpTip)
    }
}
// Move delay to it's own section, to apply to everything (Mode, notifications, etc.)
// Needs to be advanced option

// Set error message if nothing (including Mode and Notifications)?
def displayActionOption(){
    if(!settings['inputDeviceType']) return
    if(!inputDevice) return        // Can't be settings because... Hubitat is retarded and doesn't update the settings variable with app.updateSettings
    if(!settings['outputDevice']) return
    if(!sensorMapEntry) return
    if(sensorCount == 0) return

    hidden = true
    
    sectionTitle = 'Click to set start and stop action(s)</b> (Optional)'
    if(sensorMapEntry.'type' == 'bool'){
        startText = 'When ' + sensorMapEntry.'attribute' + ' ' + sensorMapEntry.'start'
        stopText = 'When ' + sensorMapEntry.'attribute' + ' ' + sensorMapEntry.'stop'
    }
    if(sensorMapEntry.'type' != 'bool'){
        startText = 'Start action'
        stopText = 'Stop action'
    }
    
    if(settings['stopAction']) sectionTitle = ''
    if(startText && stopText && (settings['ignoreScheduleChanges'] || settings['ignorePicoChanges'] || settings['ignoreMagicCubeChanges'])){
        ignoreText = ''
        if(settings['ignoreScheduleChanges']) ignoreText = 'Schedule'
        if(settings['ignorePicoChanges']) {
            if(ignoreText) ignoreText += ', '
            ignoreText += 'Pico'
        }
        if(settings['ignoreMagicCubeChanges']) {
            if(ignoreText) ignoreText += ', '
            ignoreText += 'MagicCube'
        }
        if(ignoreText) sectionTitle = 'If not changed by ' + ignoreText + ':<br>'
    }

    if(settings['startAction']) sectionTitle += '<b>' + startText + ': ' + getPlainAction(settings['startAction']).capitalize() + '</b>'
    if(settings['startAction'] && settings['stopAction']) sectionTitle += '\n'
    if(settings['stopAction']) sectionTitle += '<b>' + stopText + ': ' +  getPlainAction(settings['stopAction']).capitalize() + '</b>'

    if(settings['startAction'] && !settings['stopAction']) sectionTitle += moreOptions
    if(!settings['startAction'] && settings['stopAction']) sectionTitle += moreOptions
    section(hideable: true, hidden: hidden, sectionTitle){
        if(settings['advancedSetup']) displayIgnoreScheduleChanges()
        if(settings['advancedSetup']) displayIgnorePicoChanges()
        if(settings['advancedSetup']) displayIgnoreMagicCubeChanges()
        fieldOptions = getActionOptionsList()
        displayActionOptionFields('start', fieldOptions)
        displayActionOptionFields('stop', fieldOptions)
    }
}

def displayIgnoreScheduleChanges(){
    if(sensorMapEntry.'attribute' != 'switch') return
    if(!settings['startAction'] || !settings['stopAction']) return
    displayIgnoreScheduleChangesEnabled('ignoreScheduleChanges')
    displayIgnoreScheduleChangesDisabled('ignoreScheduleChanges')
}
def displayIgnoreScheduleChangesEnabled(fieldName){
    if(!settings[fieldName]) return
    fieldTitleTrue = 'When ' + sensorMapEntry.'attribute' + ' is changed with any Schedule, do NOT perform action.'
    fieldTitleFalse = 'Click to change.'
    displayBoolField(fieldName, fieldTitleTrue, fieldTitleFalse, false)
}
def displayIgnoreScheduleChangesDisabled(fieldName){
    if(settings[fieldName]) return
    fieldTitleTrue = 'Click to NOT perform action if ' + sensorMapEntry.'attribute' + ' is changed with any Schedule.'
    fieldTitleFalse = ''
    displayBoolField(fieldName, fieldTitleTrue, fieldTitleFalse, false)
}

def displayIgnorePicoChanges(){
    if(sensorMapEntry.'attribute' != 'switch') return
    if(!settings['startAction'] || !settings['stopAction']) return
    displayIgnorePicoChangesEnabled('ignorePicoChanges')
    displayIgnorePicoChangesDisabled('ignorePicoChanges')
}
def displayIgnorePicoChangesEnabled(fieldName){
    if(!settings[fieldName]) return
    fieldTitleTrue = 'When ' + sensorMapEntry.'attribute' + ' is changed with any Pico, do NOT perform action.'
    fieldTitleFalse = 'Click to change.'
    displayBoolField(fieldName, fieldTitleTrue, fieldTitleFalse, false)
}
def displayIgnorePicoChangesDisabled(fieldName){
    if(settings[fieldName]) return
    fieldTitleTrue = 'Click to NOT perform action if ' + sensorMapEntry.'attribute' + ' is changed with any Pico.'
    fieldTitleFalse = ''
    displayBoolField(fieldName, fieldTitleTrue, fieldTitleFalse, false)
}

def displayIgnoreMagicCubeChanges(){
    if(sensorMapEntry.'attribute' != 'switch') return
    if(!settings['startAction'] || !settings['stopAction']) return
    displayIgnoreMagicCubeChangesEnabled('ignoreMagicCubeChanges')
    displayIgnoreMagicCubeChangesDisabled('ignoreMagicCubeChanges')
}
def displayIgnoreMagicCubeChangesEnabled(fieldName){
    if(!settings[fieldName]) return
    fieldTitleTrue = 'When ' + sensorMapEntry.'attribute' + ' is changed with any MagicCube, do NOT perform action.'
    fieldTitleFalse = 'Click to change.'
    displayBoolField(fieldName, fieldTitleTrue, fieldTitleFalse, false)
}
def displayIgnoreMagicCubeChangesDisabled(fieldName){
    if(settings[fieldName]) return
    fieldTitleTrue = 'Click to NOT perform action if ' + sensorMapEntry.'attribute' + ' is changed with any MagicCube.'
    fieldTitleFalse = ''
    displayBoolField(fieldName, fieldTitleTrue, fieldTitleFalse, false)
}

def getActionOptionsList(){
    return ['on': 'Turn On', 'off': 'Turn Off', 'toggle': 'Toggle', 'resume':'Resume Schedule (or turn off)']
}

def displayActionOptionFields(type, fieldOptions){
    fieldName = type + 'Action'
    displayActionOptionCompleted(fieldName, type, fieldOptions)
    displayActionOptionIncompleted(fieldName, type, fieldOptions)
}
def displayActionOptionCompleted(fieldName, type, fieldOptions){
    if(!settings[fieldName]) return
    if(type == 'start') typeText = startText
    if(type == 'stop') typeText = stopText
    fieldTitle = typeText.capitalize() + ', then'
    displaySelectField(fieldName, fieldTitle, fieldOptions, false, true)
}
def displayActionOptionIncompleted(fieldName, type, fieldOptions){
    if(settings[fieldName]) return
    if(type == 'start') typeText = startText
    if(type == 'stop') typeText = stopText
    fieldTitle = 'Action to take on control device on ' + typeText + ':'
    displaySelectField(fieldName, fieldTitle, fieldOptions, false, true)
    if(sensorMapEntry.'type' == 'bool') infoStartText = sensorMapEntry.'start'
    if(sensorMapEntry.'type' != 'bool') infoStartText = 'start'
    if(!settings['startAction'] && !settings['stopAction']) displayInfo('Select what action to take when the ' + sensorMapEntry.'name' + ' reading meets the requirement (as "' + infoStartText + '"), or no longer meets it ("stop"). You will enter the start and stop actions below.')

}

def displayMultipleConditions(){
    if(!settings['inputDeviceType']) return
    if(!inputDevice) return        // Can't be settings because... Hubitat is retarded and doesn't update the settings variable with app.updateSettings
    if(!settings['outputDevice']) return
    if(!sensorMapEntry) return
    if(sensorMapEntry.'type' == 'bool') return
    triggerOptions = 0
    if(settings['levelThreshold'] != null) triggerOptions++
    if(settings['levelDelta']) triggerOptions++
    if(settings['levelComparison']) triggerOptions++
    if(triggerOptions < 2) return

    if(state['multipleOptionsButtonValue']) conjunctionText = ' AND '
    if(!state['multipleOptionsButtonValue']) conjunctionText = ' OR '
    def infoLevelsText = ''
    if(infoLevelsText && settings['levelDelta'] && !state['multipleOptionsButtonValue']) infoLevelsText += ' OR '
    if(settings['levelThreshold'] != null && settings['direction']) infoLevelsText = forwardDirection + ' ' + settings['levelThreshold'] + sensorMapEntry.'unitType'
    if(settings['levelThreshold'] != null && !settings['direction']) infoLevelsText = reverseDirection + ' ' + settings['levelThreshold'] + sensorMapEntry.'unitType'
    if(infoLevelsText && settings['levelDelta']) infoLevelsText += conjunctionText
    if(settings['levelDelta'] && settings['direction']) infoLevelsText += forwardDirection2 + ' ' + settings['levelDelta'] + sensorMapEntry.'unitType'
    if(settings['levelDelta'] && !settings['direction']) infoLevelsText += reverseDirection2 + ' ' + settings['levelDelta'] + sensorMapEntry.'unitType'
    if(infoLevelsText && settings['levelComparison']) infoLevelsText += conjunctionText
    if(settings['levelComparison'] && settings['direction']) infoLevelsText += settings['levelComparison'] + sensorMapEntry.'unitType' + ' ' + forwardDirection + ' ' + settings['comparisonDevice']
    if(settings['levelComparison'] && !settings['direction']) infoLevelsText += settings['levelComparison'] + sensorMapEntry.'unitType' + ' ' + reverseDirection + ' ' + settings['comparisonDevice']
    
    section(){
        if(!state['multipleOptionsButtonValue']) infoMessage = 'Any of the conditions will start the routine (' + infoLevelsText + ').'
        if(!state['multipleOptionsButtonValue'] && !settings['advancedSetup']) infoMessage += ' Select advanced options to change to AND.'
        if(settings['advancedSetup'] || state['multipleOptionsButtonValue']) {
            displayFilterButton('multipleOptionsButton')
            if(state['multipleOptionsButtonValue']) infoMessage = 'All of the conditions are required to start and stop the routine (' + infoLevelsText + ').'
            displayInfo(infoMessage, false,11)
        }
        if(!settings['advancedSetup'] && !state['multipleOptionsButtonValue']) displayInfo(infoMessage)
    }
}

def displayThresholdOption(){
    if(!settings['inputDeviceType']) return
    if(!inputDevice) return        // Can't be settings because... Hubitat is retarded and doesn't update the settings variable with app.updateSettings
    if(!settings['outputDevice']) return
    if(!sensorMapEntry) return
    if(sensorMapEntry.'type' == 'bool') return
    if(sensorCount == 0) return
    
    hidden = true
    if(getThresholdOptionErrors('levelThreshold')) hidden = false
    sectionTitle = 'Click to set ' + sensorMapEntry.'name' + ' threshold</b> (Optional)'
    if(settings['levelThreshold'] != null) sectionTitle = '<b>Run while: ' + sensorMapEntry.'name' + ' ' + forwardDirection + ' ' + settings['levelThreshold'] + sensorMapEntry.'unitType' + '</b>'

    section(hideable: true, hidden: hidden, sectionTitle){
        //display error if !validate
        fieldName = 'levelThreshold'
        displayError(getThresholdOptionErrors(fieldName))
        if(settings[fieldName] != null) displayDirectionOption('threshold', 'direction')
        displayThresholdOptionComplete(fieldName)
        displayThresholdOptionIncomplete(fieldName)
    }
}
def displayThresholdOptionComplete(fieldName){
    if(settings[fieldName] == null) return
    fieldTitle = 'Threshold:'
  
    displayTextField(fieldName, fieldTitle, 'number', false)
    if(settings[fieldName] == 0) displayWarning('Threshold value is set to zero. Remove it if it is not meant to be set to anything.')
}
def displayThresholdOptionIncomplete(fieldName){
    if(settings[fieldName] != null) return
    fieldTitle = 'Start threshold level:'
    directionText = 'less'
    if(settings['direction']) directionText = 'greater'
    unitsText = ''
    if(sensorMapEntry.'unitTypeText') unitsText = ' (in ' + sensorMapEntry.'unitTypeText' + ')'
    displayInfo('Set the ' + sensorMapEntry.'name' + ' level' + unitsText + ' to start. It will run until it is ' + directionText + ' than the threshold level.')
    displayTextField(fieldName, fieldTitle, 'number', false)
}
def getThresholdOptionErrors(fieldName){
    if(settings[fieldName] == null) return
    if(sensorMapEntry.'type' == 'bool') return
    if(settings[fieldName] < sensorMapEntry.'start' || settings[fieldName] > sensorMapEntry.'stop') return 'The ' + sensorMapEntry.'name' + ' change must be between ' + sensorMapEntry.'start' + ' and ' + sensorMapEntry.'stop' + '.'
}

def displayLevelDeltaOption(){
    if(!settings['inputDeviceType']) return
    if(!inputDevice) return        // Can't be settings because... Hubitat is retarded and doesn't update the settings variable with app.updateSettings
    if(!settings['outputDevice']) return
    if(!sensorMapEntry) return
    if(sensorMapEntry.'type' == 'bool') return
    if(sensorCount == 0) return

    hidden = true
    fieldName = 'levelDelta'
    errorMessage = getLevelDeltaOptionErrors(fieldName)
    if(errorMessage) hidden = false
    if(settings['relativeMinutes'] && !settings[fieldName]) hidden = false
    if(getMinutesError(settings['relativeMinutes'])) hidden = false
    sectionTitle = 'Click to set ' + sensorMapEntry.'name' + ' ' + forwardDirection2 + ' over time (Optional)'
    minutes = settings['relativeMinutes']
    if(!settings['relativeMinutes']) minutes = '5'
    if(settings[fieldName]) sectionTitle = '<b>Run after: ' + sensorMapEntry.'name' + ' ' + forwardDirection2 + 's ' + settings[fieldName] + sensorMapEntry.'unitType' + ' in ' + minutes + ' min.</b>'
    if(settings['advancedSetup'] && settings[fieldName] && !settings['relativeMinutes']) sectionTitle += moreOptions
    section(hideable: true, hidden: hidden, sectionTitle){
        displayError(errorMessage)
        displayLevelDeltaOptionComplete(fieldName)
        displayLevelDeltaOptionIncomplete(fieldName)
    }
}
def displayLevelDeltaOptionComplete(fieldName){
    if(!settings[fieldName]) return
    displayDirectionOption('delta', 'direction')
    displayDeltaMinutes('relativeMinutes')
    fieldTitle = sensorMapEntry.'name' + ' change:'
    displayTextField(fieldName, fieldTitle, 'decimal', true)
    def helpTip = ''
    def warnMessage = ''
    if(sensorAverage){
        if(settings['direction']) startLevel = sensorAverage + settings[fieldName]
        if(!settings['direction']) startLevel = sensorAverage - settings[fieldName]
        if(settings['direction']) stopLevel = sensorAverage + Math.round(settings[fieldName] / 10)
        if(!settings['direction']) stopLevel = sensorAverage - Math.round(settings[fieldName] / 10)
        pluralText = inputPlural + ' is'
        if(sensorCount > 1) pluralText = inputPlural + ' are'
        helpTip = 'The ' + pluralText + ' currently at ' + sensorAverage + sensorMapEntry.'unitType' + ', so it would turn the ' + outputPlural + ' on if, within ' + minutes + ' minutes, ' + sensorMapEntry.'name' + ' were to ' + forwardDirection2 + ' to ' + startLevel + sensorMapEntry.'unitType' + ' (and turn off only when back to at least ' + stopLevel + sensorMapEntry.'unitType' + ').'
    }
    displayInfo(helpTip)
    if(!settings['advancedSetup']) displayInfo('Select Advanced Setup for more options.')
    //   if(settings['direction'] && (settings['levelDelta'] + sensorAverage > 100)) warnMessage = 'The current humidity is ' + sensorAverage + sensorMapEntry.'unitType' + ' so an increase of ' + settings['levelDelta'] + sensorMapEntry.'unitType' + ' (to ' + (settings['levelDelta'] + sensorAverage) + sensorMapEntry.'unitType' + ') is not possible with the current conditions.'
    //   if(!settings['direction'] && (sensorAverage - settings['levelDelta'] < 0)) warnMessage = 'The current humidity is ' + sensorAverage + sensorMapEntry.'unitType' + ' so a decrease of ' + settings['levelDelta'] + sensorMapEntry.'unitType' + ' (to ' + (sensorAverage - settings['levelDelta']) + sensorMapEntry.'unitType' + ') is not possible with the current conditions.'
    displayWarning(warnMessage)
}
def displayLevelDeltaOptionIncomplete(fieldName){
    if(settings[fieldName]) return
    displayError(getMinutesError(settings['relativeMinutes']))
    displayDeltaMinutes('relativeMinutes')
    sensorText = sensorMapEntry.'name' + ' (' + sensorMapEntry.'unitTypeText' + ')'
    if(!sensorMapEntry.'unitType') sensorText = sensorMapEntry.'name'
    fieldTitle = sensorText + ' change within ' + settings['relativeMinutes'] + ' minutes:'
    if(!settings['relativeMinutes']) fieldTitle = sensorText + ' ' + forwardDirection2 + ' within 5 minutes:'
    displayTextField(fieldName, fieldTitle, 'decimal', true)
    displayInfo('It will continue to run until back within 10% of the original value.')
    if(!settings['advancedSetup']) displayInfo('Select Advanced Setup for more options.')
}
def getLevelDeltaOptionErrors(fieldName){
    if(!settings[fieldName]) return
    if(sensorMapEntry.'type' == 'bool') return
    if(settings[fieldName] >= (sensorMapEntry.'stop' - sensorMapEntry.'start')) return 'The ' + sensorMapEntry.'name' + ' change must be less than ' + (sensorMapEntry.'stop' - sensorMapEntry.'start') + '.'
}

def displayComparisonOption(){
    resetComparisonDevices('comparisonDevice')
    if(!settings['inputDeviceType']) return
    if(!inputDevice) return        // Can't be settings because... Hubitat is retarded and doesn't update the settings variable with app.updateSettings
    if(!settings['outputDevice']) return
    if(!settings['advancedSetup'] && !settings['comparisonDevice'] && !settings['levelComparison']) return
    if(!sensorMapEntry) return
    
    if(!app.label) return
    if(settings['inputDevice'].size() < 2) return
    fieldName = 'comparisonDevice'
    
    fieldOptions = getComparisonDeviceList()
    if(!fieldOptions) {
        putLog(603, 'error', 'Failed building comparison device list (comparisonOptionProcessOutputDeviceList).')
        return
    }
    if(fieldOptions) {
        fieldName += 'Id'
    }

    hidden = true
    if(settings['comparisonDevice'] && !settings['levelComparison'] && sensorMapEntry.'type' != 'bool') hidden = false
    if(!settings['comparisonDevice'] && settings['levelComparison'] && sensorMapEntry.'type' != 'bool') hidden = false
    //if(getThresholdOptionErrors('levelThreshold')) hidden = false
    section(hideable: true, hidden: hidden, getComparisonOptionTitle()){
        if(sensorCount == 0) displayError('You can\'t select all devices as comparison devices. Leave at least one unselected (below) to be the primary sensor which will trigger action(s).')
        //display error if !validate
        //displayError(getThresholdOptionErrors(fieldName))
        displayComparisonDeviceOptionComplete(fieldName, fieldOptions)
        displayComparisonDeviceOptionIncomplete(fieldName, fieldOptions)
        fieldName = 'levelComparison'
        if(settings[fieldName] && sensorMapEntry.'type' == 'bool') displayDirectionOption('comparison', 'direction')
        //displayError(getThresholdOptionErrors(fieldName))
        displayComparisonLevelOptionComplete(fieldName)
        displayComparisonLevelOptionIncomplete(fieldName)
        displayInfo(getComparisonOptionHelptip())
    }
}
def displayComparisonDeviceOptionComplete(fieldName, fieldOptions){
    if(!settings[fieldName]) return
    fieldTitle = 'Control device:'
    displaySelectField(fieldName, fieldTitle, fieldOptions, true, true)
    deviceText = 'sensor is'
}
def displayComparisonDeviceOptionIncomplete(fieldName, fieldOptions){
    if(settings[fieldName]) return
    fieldTitle = 'Select the control sensor (that the primary sensor will be compared to):'
    displaySelectField(fieldName, fieldTitle, fieldOptions, true, true)
    displayInfo('If the sensor you\'d like as control sensor ins\'t listed, add it as a ' + sensorMapEntry.'name' + ' Sensor above.')
}
def getComparisonOptionTitle(){
    if(!settings['levelComparison'] && !settings['comparisonDevice']) return 'Click to set compare to a control sensor (Optional)'
    inputDeviceText = 'sensor(s)'
    if(settings['inputDevice']) inputDeviceText = 'sensor'
    if(sensorCount > 1) inputDeviceText = 'sensors'
    comparisonText = 'control sensor(s)'
    if(settings['comparisonDevice']) comparisonText = 'control sensor'
    if(settings['comparisonDevice'] && settings['comparisonDevice'].size() > 1) comparisonText = 'control sensors'
    levelText = ''
    if(settings['levelComparison']) levelText = settings['levelComparison'] + sensorMapEntry.'unitType' + ' '
    if(sensorMapEntry.'type' == 'bool') directionText = 'different from'
    if(settings['direction'] && sensorMapEntry.'type' == 'range') directionText = 'over'
    if(!settings['direction'] && sensorMapEntry.'type' == 'range') directionText = 'under'

    return '<b>Run while:</b> Primary ' + inputDeviceText + ' is <b>' + levelText + directionText + '</b> ' + comparisonText + '</b>'
}
def getComparisonOptionHelptip(){
    if(!sensorMapEntry) return
    if(!comparisonDevice) return        // Can't be settings because... Hubitat is retarded and doesn't update the settings variable with app.updateSettings
    inputDeviceText = 'Primary sensor is'
    if(sensorCount > 1) inputDeviceText = 'Primary sensors are'
    comparisonText = 'Control sensor is'
    if(settings['comparisonDevice'] && settings['comparisonDevice'].size() > 1) comparisonText = 'Control sensors are'
    if(sensorMapEntry.'type' == 'bool'){
        if(sensorCount == 0) return
        comparisonDeviceText = ''
        settings['comparisonDevice'].each{singleDevice->
            deviceState = singleDevice.('current' + sensorMapEntry.'attribute'.capitalize())
            if(comparisonDeviceText && comparisonDeviceText != deviceState) comparisonDeviceText = 'both ' + comparisonDeviceText + ' and ' + deviceState
            if(!comparisonDeviceText) comparisonDeviceText = deviceState
        }
        inputDeviceText = ''
        settings['inputDevice'].each{singleDevice->
            if(!settings['comparisonDeviceId'].contains(singleDevice.id.toString())){
                deviceState = singleDevice.('current' + sensorMapEntry.'attribute'.capitalize())
                if(inputDeviceText && inputDeviceText != deviceState) inputDeviceText = 'both ' + inputDeviceText + ' and ' + deviceState
                if(!inputDeviceText) inputDeviceText = deviceState
            }
        }
        return comparisonText + ' ' + comparisonDeviceText + '. ' + inputDeviceText + ' ' + settings['inputDevice'] + '.'
    }
    
    return comparisonText + ' average ' + getComparisonSensorAverage() + sensorMapEntry.'unitType' + '. ' + inputDeviceText + ' average ' + sensorAverage + sensorMapEntry.'unitType' + '.'
}
def displayComparisonLevelOptionComplete(fieldName){
    if(!settings[fieldName]) return
    if(!settings['comparisonDevice']) return
    if(sensorMapEntry.'type' == 'bool') return
    displayDirectionOption('comparison', 'direction')
    if(settings['direction']) fieldTitle = sensorMapEntry.'unitType' + ' over:'
    if(!settings['direction']) fieldTitle = sensorMapEntry.'unitType' + ' under:'
  
    displayTextField(fieldName, fieldTitle, 'number', false)
}
def displayComparisonLevelOptionIncomplete(fieldName){
    if(settings[fieldName]) return
    if(!settings['comparisonDevice']) return
    if(sensorMapEntry.'type' == 'bool') return
    if(settings['direction']) fieldTitle = 'Value over ' + settings['comparisonDevice'] + ' to start:'
    if(!settings['direction']) fieldTitle = 'Value under ' + settings['comparisonDevice'] + ' to start:'
    if(settings['comparisonDevice']) displayTextField(fieldName, fieldTitle, 'number', true)
    if(!settings['comparisonDevice']) displayTextField(fieldName, fieldTitle, 'number', false)
}
//def getThresholdOptionErrors(fieldName){
//    if(!settings[fieldName]) return
//    if(settings[fieldName] < sensorMapEntry.'start' || settings[fieldName] > sensorMapEntry.'stop') return 'The ' + sensorMapEntry.'name' + ' change must be between ' + sensorMapEntry.'start' + ' and ' + sensorMapEntry.'stop' + '.'
//}
def getComparisonDeviceList(){
    if(!settings['inputDevice']) return
    deviceList = [:]
    settings['inputDevice'].each{singleDevice->
        deviceList.put([singleDevice.'id', getDeviceName(singleDevice)])
    }
    return deviceList.sort{it.value.toLowerCase()}
}

def displayDirectionOption(type, fieldName){
    if(type ==  'threshold') fieldTitle = 'Start if ' + sensorMapEntry.'name' + ' is <b>' + forwardDirection + '</b> ' + settings['levelThreshold'] + sensorMapEntry.'unitType' + '. Click for ' + reverseDirection + '.'
    if(type ==  'delta') fieldTitle = 'Start if ' + sensorMapEntry.'name' + ' <b>' + forwardDirection2 + 's</b> ' + settings['levelDelta'] + sensorMapEntry.'unitType' + ' in ' + minutes + ' minutes. Click for ' + reverseDirection2 + 's.'
    if(type ==  'comparison') fieldTitle = 'Start if [insert primary] is  ' + settings['levelComparison'] + sensorMapEntry.'unitType' + ' <b>' + forwardDirection + '</b> ' + settings['comparisonDevice'] + '. Click for ' + reverseDirection + '.'
    fieldTitle = addFieldName(fieldTitle, fieldName)
    input fieldName, 'bool', title: fieldTitle, submitOnChange:true
}

def displayDeltaMinutes(fieldName){
    if(!settings['advancedSetup'] && !settings[fieldName]) return
    displayError(getMinutesError(settings['relativeMinutes']))
    displayDeltaMinutesComplete(fieldName)
    displayDeltaMinutesIncomplete(fieldName)
}
def displayDeltaMinutesComplete(fieldName){
    if(!settings[fieldName]) return
    fieldTitle = 'Interval (minutes):'
    displayTextField(fieldName, fieldTitle, 'number', false)
}
def displayDeltaMinutesIncomplete(fieldName){
    if(settings[fieldName]) return
    fieldTitle = 'Minutes between change (Optional: default 5)'
    displayTextField(fieldName, fieldTitle, 'number', false)
}

def displayChangeModeOption(){
    if(!settings['inputDeviceType']) return
    if(!inputDevice) return        // Can't be settings because... Hubitat is retarded and doesn't update the settings variable with app.updateSettings
    if(!settings['outputDevice']) return
    if(!sensorMapEntry) return
    if(sensorCount == 0) return

    hidden = true
    if(settings['startMode'] || settings['stopMode']) hidden = false
    if(settings['startMode'] && settings['stopMode']) hidden = true

    sectionTitle = 'Click to set Mode change (Optional)'
    if(settings['startMode']) sectionTitle = '<b>On ' + startText + ': Set Mode to ' + settings['startMode'] + '</b>'
    if(settings['startMode'] && settings['stopMode']) sectionTitle += '<br>'
    if(settings['stopMode']) sectionTitle += '<b>On stop: Set Mode to ' + settings['stopMode'] + '</b>'
    if(settings['startMode'] && !settings['stopMode']) sectionTitle += moreOptions
    if(!settings['startMode'] && settings['stopMode']) sectionTitle += moreOptions
    section(hideable: true, hidden: hidden, sectionTitle){
        input 'startMode', 'mode', title: 'Set Hubitat\'s "Mode" on ' + startText + '?', width: 6, submitOnChange:true
        input 'stopMode', 'mode', title: 'Set Hubitat\'s "Mode" on ' + stopText + '?', width: 6, submitOnChange:true
    }
}

def displayRunTimeOption(){
    if(!settings['inputDeviceType']) return
    if(!inputDevice) return        // Can't be settings because... Hubitat is retarded and doesn't update the settings variable with app.updateSettings
    if(!settings['outputDevice']) return
    if(!sensorMapEntry) return
    if(sensorCount == 0) return
    
    hidden = true
    if(settings['runTimeMinimum'] && settings['runTimeMaximum'] && settings['runTimeMinimum'] >= settings['runTimeMaximum']) hidden = false
    if(settings['runTimeMinimum'] && !settings['runTimeMaximum']) hidden = false
    if(!settings['runTimeMinimum'] && settings['runTimeMaximum']) hidden = false
    if(getMinutesError(settings['runTimeMinimum'])) hidden = false
    if(getMinutesError(settings['runTimeMaximum'])) hidden = false

    sectionTitle = ''
    if(!settings['runTimeMinimum'] && !settings['runTimeMaximum']) sectionTitle = 'Click to set run time (Optional)'
    if(settings['runTimeMinimum']) sectionTitle =  '<b>Minimum run time: ' + settings['runTimeMinimum'] + ' min.</b>'
    if(settings['runTimeMinimum'] && settings['runTimeMaximum']) sectionTitle += '<br>'
    if(settings['runTimeMaximum']) sectionTitle += '<b>Maximum run time: ' + settings['runTimeMaximum'] + ' min.</b>'
    if(settings['runTimeMinimum'] && !settings['runTimeMaximum']) sectionTitle += moreOptions
    if(!settings['runTimeMinimum'] && settings['runTimeMaximum']) sectionTitle += moreOptions

    section(hideable: true, hidden: hidden, sectionTitle){
        displayError(getRunTimeMaximumError('runTimeMinimum'))
        displayError(getRunTimeMaximumError('runTimeMaximum'))
        if(settings['runTimeMinimum'] && settings['runTimeMaximum'] && settings['runTimeMinimum'] == settings['runTimeMaximum']) displayWarning('Having the same maximum and minimum run time will force it to stop at ' + settings['runTimeMinimum'] + ' minutes. Setting just maximum run time (with no other requirements to stop) would accomplish the same thing (or, set a delay time).')

        displayRunTimeMinimum()
        displayRunTimeMaximum()
        //displayRunTimeMaximumManual()
    }
}

def displayRunTimeMinimum(){
    if(!getMinutesError(settings['runTimeMinimum']) && getMinutesError(settings['runTimeMaximum'])) return
    fieldName = 'runTimeMinimum'
    displayRunTimeMinimumCompleted(fieldName)
    displayRunTimeMinimumIncompleted(fieldName)
}
def displayRunTimeMinimumCompleted(fieldName){
    if(!settings[fieldName]) return
    fieldTitle = 'Minimum minutes:'
    displayTextField(fieldName, fieldTitle, 'number', false)
}
def displayRunTimeMinimumIncompleted(fieldName){
    if(settings[fieldName]) return
    fieldTitle = 'Run for at least (minutes):'
    displayTextField(fieldName, fieldTitle, 'number', false)
    message = 'Number of minutes it must run before stopping regardless of ' + sensorMapEntry.'name' + ', to prevent "cycling".'
    displayInfo(message)
    message = ''
    if(settings['startDelay'] && !settings['stopDelay']) message += ' Note that the start delay time will not affect the maximum run time (that is, the minimum run time is from when the start conditions are met, not when the start actions are performed.)'
    if(settings['startDelay'] && settings['stopDelay']) message += ' Note that minimum run time is not affected by start and stop delay times (that is, the minimum run time is from when the start/stop conditions are met, not when the start/stop actions are performed.)'
    if(!settings['startDelay'] && settings['stopDelay']) message += ' Note that stop delay time will not affect the maximum run time (that is, the minimum run time is from when the stop conditions are met, not when the stop actions are performed.)'
    displayInfo(message)
}

def displayRunTimeMaximum(){
    if(getMinutesError(settings['runTimeMinimum'])) return
    fieldName = 'runTimeMaximum'
    displayRunTimeMaximumCompleted(fieldName)
    displayRunTimeMaximumIncompleted(fieldName)
}
def displayRunTimeMaximumCompleted(fieldName){
    if(!settings[fieldName]) return
    fieldTitle = 'Maximum minutes:'
    if(settings['startDelay'] && settings['startDelay'] >= settings[fieldName]) displayWarning('The start action will never occur, because the delay time (' + settings['startDelay'] + ' minutes) exceeds the maximum runtime (' + settings[fieldName] + ' minutes).')
    displayTextField(fieldName, fieldTitle, 'number', false)
    message = ''
    if(settings['startDelay'] && !settings['stopDelay']) message += ' Note that the start delay time will not be affected by the maximum run time.'
    if(settings['startDelay'] && settings['stopDelay']) message += ' Note that minimum run time is not affected by start and stop delay times.'
    if(!settings['startDelay'] && settings['stopDelay']) message += ' Note that stop delay time will not be affected by the maximum run time.'
    displayInfo(message)
}
def displayRunTimeMaximumIncompleted(fieldName){
    if(settings[fieldName]) return
    fieldTitle = 'Run for no more than (minutes):'
    displayTextField(fieldName, fieldTitle, 'number', false)
    message = 'Number of minutes to run after which it will stop regardless of ' + sensorMapEntry.'name' + '. (Will not start again for the same duration.)'
    displayInfo(message)
    message = ''
    if(settings['startDelay'] && !settings['stopDelay']) message += ' Note that the start delay time will not affect the maximum run time.'
    if(settings['startDelay'] && settings['stopDelay']) message += ' Note that minimum run time is not affected by start and stop delay times.'
    if(!settings['startDelay'] && settings['stopDelay']) message += ' Note that stop delay time will not affect the maximum run time.'
    displayInfo(message)
}
def getRunTimeMaximumError(fieldName){
    if(!settings[fieldName]) return
    if(getMinutesError(settings[fieldName])) return getMinutesError(settings[fieldName])
    if(fieldName == 'runTimeMinimum' && settings['runTimeMaximum'] && settings['runTimeMinimum'] > settings['runTimeMaximum']) return 'Minimum run time must be less than maximum run time.'
}

def compareDeviceLists(multiDevice1, multiDevice2){
    multiDevice1?.any{first->
        multiDevice2?.any{second->
            if(first.id == second.id) return true
        }
    }
}

def setLightOptions(){
    if(!settings['advancedSetup'] && !settings['startBrightnessLevel'] && !settings['stopBrightnessLevel'] && !settings['startColorTemperatureLevel'] && !settings['stopColorTemperatureLevel'] && !settings['startHueLevel'] && !settings['stopHueLevel'] && !settings['startSaturationLevel'] && !settings['stopSaturationLevel']) return
    if(!settings['inputDeviceType']) return
    if(!settings['inputDevice']) return        // Can't be settings because... Hubitat is retarded and doesn't update the settings variable with app.updateSettings
    if(!settings['outputDevice']) return

    if(!parent.checkIsDimmableMulti(settings['outputDevice'], app.label)) return
    if(sensorCount == 0) return

    sectionTitle = getLightOptionsSectionTitle()
    // brightness, color and color temperature levels section title

    hidden = true
    //if !validate brightness, color or color temperature, hidden = false
    section(hideable: true, hidden: hidden, sectionTitle){
        if(getParent() && !parent.validateLevels(settings['startBrightnessLevel'],'brightness',app.label)) displayError('Brightness must be between 1 and 100.')
        if(getParent() && !parent.validateLevels(settings['startColorTemperatureLevel'],'colorTemperature', app.label)) displayError('Color temperature must be between ' + parent.CONSTMinimumColorTemperature() + ' and ' + parent.CONSTMaximumColorTemperature() + '.')
        if(getParent() && !parent.validateLevels(settings['startHueLevel'],'hue',app.label)) displayError('Hue must be between 1 and 360.')
        if(getParent() && !parent.validateLevels(settings['startSaturationLevel'],'saturation',app.label)) displayError('Saturation must be between 1 and 100.')

        // display error if !validate
        displayBrightnessOption()
        displayColorTemperatureOption()
        displayHueOption()
        displaySatOption()
    }
}

def getLightOptionsSectionTitle(){
    def sectionTitle = ''
    if(!settings['startBrightnessLevel'] && !settings['startColorTemperatureLevel'] && !settings['startHueLevel'] && !settings['startSaturationLevel']) sectionTitle = 'Click to set light options (Optional)'
    if(settings['startBrightnessLevel']) sectionTitle += '<b>On ' + startText + ': Set brightness to ' + settings['startBrightnessLevel'] + '%</b>'
    if(settings['startColorTemperatureLevel']) {
        if(settings['startBrightnessLevel']) sectionTitle += '<br>'
        sectionTitle += '<b>On ' + startText + ': Set color temperature to ' + settings['startColorTemperatureLevel'] + 'K</b>'
    }
    if(settings['startHueLevel']) {
        if(settings['startBrightnessLevel']) sectionTitle += '<br>'
        sectionTitle += '<b>On ' + startText + ': Set hue to ' + settings['startHueLevel'] + '°</b>'
    }
    if(settings['startSaturationLevel']) {
        if(settings['startBrightnessLevel'] || settings['startColorTemperatureLevel'] || settings['startHueLevel']) sectionTitle += '<br>'
        sectionTitle += '<b>On ' + startText + ': Set saturation to ' + settings['startSaturationLevel'] + '%</b>'
    }
    if(settings['startBrightnessLevel'] || settings['startColorTemperatureLevel'] || settings['startHueLevel'] || settings['startSaturationLevel']) {
        if(!settings['startBrightnessLevel'] || (!settings['startColorTemperatureLevel'] && (!settings['startHueLevel'] || !settings['startSaturationLevel']))) sectionTitle += moreOptions
    }
    return sectionTitle
}

def displayBrightnessOption(){
    if(!settings['advancedSetup'] && !settings['startBrightnessLevel']) return
    if(!parent.checkIsDimmableMulti(settings['outputDevice'], app.label)) return
    fieldName = 'startBrightnessLevel'
    displayBrightnessOptionCompleted(fieldName)
    displayBrightnessOptionIncompleted(fieldName)
}
def displayBrightnessOptionCompleted(fieldName){
    if(!settings[fieldName]) return
    fieldTitle = startText.capitalize() + ' brightness:'
    displayTextField(fieldName, fieldTitle, 'number', false)
}
def displayBrightnessOptionIncompleted(fieldName){
    if(settings[fieldName]) return
    fieldTitle = 'Set brightness on ' + startText + ':'
    displayTextField(fieldName, fieldTitle, 'number', false)
}

def displayColorTemperatureOption(){
    if(!settings['advancedSetup'] && !settings['startColorTemperatureLevel']) return
    if(!parent.checkIsColorTemperatureMulti(settings['outputDevice'], app.label)) return
    fieldName = 'startColorTemperatureLevel'
    displayColorTemperatureOptionCompleted(fieldName)
    displayColorTemperatureOptionIncompleted(fieldName)

}
def displayColorTemperatureOptionCompleted(fieldName){
    if(!settings[fieldName]) return
    fieldTitle = startText.capitalize() + ' color temperature:'
    displayTextField(fieldName, fieldTitle, 'number', false)
    displayInfo('Only color temperature or hue/saturation can be set. 3000 is warm white, 4000 is cool white, and 5000 is daylight.')
}
def displayColorTemperatureOptionIncompleted(fieldName){
    if(settings[fieldName]) return
    fieldTitle = 'Set color temperature on ' + startText + ':'
    displayTextField(fieldName, fieldTitle, 'number', false)
    displayInfo('Only color temperature or hue/saturation can be set, not both. Color temperature is from ' + parent.CONSTMinimumColorTemperature() + ' to ' + parent.CONSTMaximumColorTemperature() + ' where lower is more yellow and higher is more blue; 3000 is warm white, 4000 is cool white, and 5000 is daylight.')
}

def displayHueOption(){
    if(!settings['advancedSetup'] && !settings['startHueLevel'] && !settings['startSaturationLevel']) return
    if(settings['startColorTemperatureLevel']) return
    if(!parent.checkIsColorMulti(settings['outputDevice'], app.label)) return
    fieldName = 'startHueLevel'
    displayHueOptionCompleted(fieldName)
    displayHueOptionIncompleted(fieldName)

}
def displayHueOptionCompleted(fieldName){
    if(!settings[fieldName]) return
    fieldTitle = startText.capitalize() + ' hue:'
    displayTextField(fieldName, fieldTitle, 'number', false)
    displayInfo('Red = 1 (and 360). Orange = 29; yellow = 58; green = 94; turquiose = 180; blue = 240; purple = 270.')
}
def displayHueOptionIncompleted(fieldName){
    if(settings[fieldName]) return
    fieldTitle = 'Set hue on ' + startText + ':'
    displayTextField(fieldName, fieldTitle, 'number', false)
    
    displayInfo('Hue is degrees from 1 to 360 around a color wheel, where red is 1 (and 360). Orange = 29; yellow = 58; green = 94; turquiose = 180; blue = 240; purple = 270 (may vary by device).')
}

def displaySatOption(){
    if(!settings['advancedSetup'] && !settings['startHueLevel'] && !settings['stopHueLevel'] && !settings['startSaturationLevel'] && !settings['stopSaturationLevel']) return
    if(settings['startColorTemperatureLevel']) return
    if(!parent.checkIsColorMulti(settings['outputDevice'], app.label)) return
    fieldName = 'startSaturationLevel'
    displaySatOptionCompleted(fieldName)
    displaySatOptionIncompleted(fieldName)
}
def displaySatOptionCompleted(fieldName){
    if(!settings[fieldName]) return
    fieldTitle = startText.capitalize() + ' saturation:'
    displayTextField(fieldName, fieldTitle, 'number', false)
}
def displaySatOptionIncompleted(fieldName){
    if(settings[fieldName]) return
    fieldTitle = 'Set saturation on ' + startText + ':'
    displayTextField(fieldName, fieldTitle, 'number', false)
    displayInfo('Saturation is the percent of color, as opposed to white. Lower numbers will appear more washed out, and higher numbers more vibrant.')
}

def displayAlertOptions(){
    if(!settings['advancedSetup']) return
    if(!settings['inputDeviceType']) return
    if(!inputDevice) return        // Can't be settings because... Hubitat is retarded and doesn't update the settings variable with app.updateSettings
    if(!settings['outputDevice']) return
    if(!parent.pushNotificationDevice && !parent.speechDevice) return
    if(sensorCount == 0) return

    hidden = true
    if(settings['pushNotification']) hidden = false
    if(settings['speech']) hidden = false
    if((settings['pushNotification'] || settings['speech']) && !settings['notificationStartStop']) hidden = false

    // Get push notification device(s) from parent (if applicable)
    if(parent.pushNotificationDevice){
        state.pushFilteredList = [:]
        countPushDevices = 0
        parent.pushNotificationDevice.each{
            pushDeviceId = it.id
            state.pushFilteredList[pushDeviceId] = getDeviceName(it)
            countPushDevices++
                }
        if(countPushDevices == 1) {
            settings['pushNotificationDevice'] = [:]
            settings['pushNotificationDevice'][getDeviceName(it)] = pushDeviceId
        }
    }

    // Get speech device(s) from parent (if applicable)
    if(parent.speechDevice){
        state.speechFilteredList = [:]
        countSpeechDevices = 0
        parent.speechDevice.each{
            speechDeviceId = it.id
            state.speechFilteredList[speechDeviceId] = getDeviceName(it)
            countSpeechDevices++
                }
        if(countSpeechDevices == 1) {
            settings['speechDevice'] = [:]
            settings['speechDevice'][getDeviceName(it)] = speechDeviceId
        }
    }
    
    sectionTitle = ''
    if(settings['notificationStartStop']) sectionTitle = '<b>On ' + settings['notificationStartStop'] + ', '
    if(settings['notificationStartStop'] == 'both') sectionTitle = '<b>On ' + startText + ' and ' + stopText + ', '

    if(settings['pushNotification'] && settings['speech']) sectionTitle += 'send notification and speak text</b>'
    if(settings['pushNotification'] && !settings['speech']) sectionTitle += 'send notification</b>'
    if(!settings['pushNotification'] && settings['speech']) sectionTitle += 'speak text</b>'
    if(!settings['notificationStartStop']) sectionTitle = '<b>' + sectionTitle.capitalize()
    if(settings['pushNotification'] && !settings['speech']) sectionTitle += moreOptions
    if(!settings['pushNotification'] && settings['speech']) sectionTitle += moreOptions
    
    if(!settings['speech'] && !settings['pushNotification']) sectionTitle = 'Click to send notifications (Optional)'

    section(hideable: true, hidden: hidden, sectionTitle){
        if(parent.pushNotificationDevice){
            if(countPushDevices > 1) input 'pushNotificationDevice', 'enum', title: 'Push notification device(s)?', options: state.pushFilteredList, multiple: true, submitOnChange: true

            input 'pushNotification', 'text', title: 'Text of push notification to send?', submitOnChange:true
            if(countPushDevices == 1) displayInfo('Push notifications will use the device ' + pushDeviceName+ '. To use other(s), add it in the Master app.')
        }

        if(parent.speechDevice){
            if(countSpeechDevices > 1) input 'speechDevice', 'enum', title: 'Text-to-speech device to use', options: state.speechFilteredList, multiple: true, submitOnChange: true

            input 'speech', 'text', title: 'Text-to-speech announcement?', submitOnChange:true
            if(countSpeechDevices == 1) displayInfo('Text-to-speech will use the device ' + speechDeviceName + '. To use other(s), add it in the Master app.')
        }
        if(settings['pushNotification'] && settings['speech']) action = 'Notice and speak'
        if(settings['pushNotification'] && !settings['speech']) action = 'Push notice'
        if(!settings['pushNotification'] && settings['speech']) action = 'Speak'

        sectionTitle = action + ' on start or stop? (Required)'
        
        if((settings['pushNotificationDevice'] && settings['pushNotification']) || (settings['speechDevice'] && settings['speech'])) input 'notificationStartStop', 'enum', title: sectionTitle, multiple: false, width: 12, options: ['start': 'Start', 'stop': 'Stop', 'both': 'Both start and stop'], submitOnChange:true
    }
}

def resetInputDevices(deviceName){
    if(!deviceName) return
    setInputDeviceById(deviceName + 'Id', deviceName, sensorMapEntry.'capability')
}

// Not used in cube and sensor (might should be?)
def setOutputDeviceById(deviceIdName, deviceName, capability){
    if(!settings[deviceIdName]) return
    if(!(parentDeviceList = parent.getDeviceList())) return
    newVar = []
    settings[deviceIdName].each{deviceId->
         settings['outputDevice'].find{singleDevice->
            if(singleDevice.id == deviceId){
                newVar.add(singleDevice)
            }
        }
    }
    app.updateSetting(deviceName, [type: 'capability.' + capability, value: newVar])
}

def resetComparisonDevices(deviceName){
    if(!deviceName) return
    app.removeSetting(deviceName)
    setComparisonDeviceById(deviceName + 'Id', deviceName, settings['inputDeviceType'])
}
def setComparisonDeviceById(deviceIdName, deviceName, capability){
//This doesn't work for comparison device
    if(!settings[deviceIdName]) return
    if(!settings['inputDevice']) return
    newVar = []
    settings[deviceIdName].each{singleDeviceId->
        settings['inputDevice'].find{singleDevice->
            if(singleDevice.id.toString() == singleDeviceId.toString()){
                newVar.add(singleDevice)
            }
        }
    }
    app.updateSetting(deviceName, [type: 'capability.' + capability, value: newVar])
}

def buildSensorMap(){
    // get network status attribute(s)
    return [[name:'Acceleration', attribute:'acceleration', capability:'accelerationSensor', type:'bool', start:'active', stop:'inactive', advanced:false],
            [name:'Air Quality', attribute:'airQualityIndex', capability:'airQuality', type:'range', start:0, stop:500, unitType:'ppm', unitTypeText:'parts per million', advanced:true],
            [name:'Battery', attribute:'battery', capability:'battery', type:'range', start:0, stop:100, unitType:'%', unitTypeText:'percent', advanced:true],
            [name:'Beacon', attribute:'presence', capability:'beacon', type:'bool', start:'present', stop:'not present', advanced:true],
            [name:'Carbon Dioxide', attribute:'carbonDioxide', capability:'carbonDioxideMeasurement', type:'range', start:0, stop:1000000, unitType:'ppm', unitTypeText:'parts per million', advanced:true],
            [name:'Carbon Monoxide', attribute:'carbonMonoxide', capability:'carbonMonoxideDetector', type:'bool', start:'detected', stop:'clear', advanced:true],
            [name:'Contact (door/window)', attribute:'contact', capability:'contactSensor', type:'bool', start:'open', stop:'closed', advanced:false],
            [name:'Current', attribute:'amperage', capability:'currentMeter', type:'range', start:0, stop:1000, unitType:'a', unitTypeText:'amps', advanced:true],
            [name:'Door Control', attribute:'door', capability:'doorControl', type:'bool', start:'open', stop:'closed', advanced:true],
            [name:'Energy', attribute:'energy', capability:'energyMeter', type:'range', start:0, stop:100000, unitType:'KWh', unitTypeText:'Kilowatt hours', advanced:true],
            [name:'Flow Rate', attribute:'rate', capability:'liquidFlowRate', type:'range', start:0, stop:500, unitType:'gpm or lpm', unitTypeText:'gallons/liters per minute', advanced:true],
            [name:'Garage Door Control', attribute:'door', capability:'garageDoorControl', type:'bool', start:'open', stop:'closed', advanced:true],
            [name:'Natural Gas', attribute:'naturalGas', capability:'gasDetector', type:'bool', start:'detected', stop:'clear', advanced:true],
            [name:'Humidity', attribute:'humidity', capability:'relativeHumidityMeasurement', type:'range', start:0, stop:100, unitType:'%', unitTypeText:'percent', advanced:false],
            [name:'Illuminance', attribute:'illuminance', capability:'illuminanceMeasurement', type:'range', start:0, stop:5000, unitType:'lux', unitTypeText:'lux', advanced:false],
            [name:'Motion', attribute:'motion', capability:'motionSensor', type:'bool', start:'active', stop:'inactive', advanced:false],
            [name:'Moisture', attribute:'water', capability:'waterSensor', type:'bool', start:'wet', stop:'dry', advanced:false],
            [name:'Network Status', attribute:'online', capability:'networkStatus', type:'bool', start:'online', stop:'offline', advanced:false],
            [name:'pH', attribute:'pH', capability:'pHMeasurement', type:'range', start:0, stop:14, unitType:'', unitTypeText:'', advanced:true],
            [name:'Power', attribute:'power', capability:'powerMeter', type:'range', start:0, stop:10000, unitType:'W', unitTypeText:'Watts', advanced:true],
            [name:'Presence', attribute:'presence', capability:'presenceSensor', type:'bool', start:'present', stop:'not present', advanced:false],
            [name:'Pressure', attribute:'pressure', capability:'pressureMeasurement', type:'range', start:0, stop:100000, unitType:'Pa', unitTypeText:'Pascals', advanced:true],
            [name:'Shock', attribute:'shock', capability:'shockSensor', type:'bool', start:'detected', stop:'clear', advanced:true],
            [name:'Signal Strength (lqi)', attribute:'lqi', capability:'signalStrength', type:'range', start:0, stop:255, advanced:true],
            [name:'Signal Strength (rssi)', attribute:'rssi', capability:'signalStrength', type:'range', start:0, stop:255, advanced:true],
            [name:'Sleep', attribute:'sleeping', capability:'sleepSensor', type:'bool', start:'sleeping', stop:'not sleeping', advanced:true],
            [name:'Smoke', attribute:'smoke', capability:'smokeDetector', type:'bool', start:'detected', stop:'clear', advanced:true],
            [name:'Sound', attribute:'sound', capability:'soundSensor', type:'bool', start:'detected', stop:'clear', advanced:true],
            [name:'Sound Volume', attribute:'soundPressureLevel', capability:'soundPressureLevel', type:'range', start:0, stop:150, unitType:'dB', unitTypeText:'decibels', advanced:true],
            [name:'Steps', attribute:'steps', capability:'stepSensor', type:'range', start:0, stop:100000, unitType:'steps', unitTypeText:'steps', advanced:true],
            [name:'Switch', attribute:'switch', capability:'switch', type:'bool', start:'on', stop:'off', advanced:false],
            [name:'Temperature', attribute:'temperature', capability:'temperatureMeasurement', type:'range', start:-100, stop:250, unitType:'°' + location.temperatureScale, unitTypeText:'degrees ' + location.temperatureScale, advanced:false],
            [name:'Ultraviolet Index', attribute:'ultravioletIndex', capability:'ultravioletIndex', type:'range', start:1, stop:11, unitType:'', unitTypeText:'', advanced:true],
            [name:'Valve', attribute:'valve', capability:'valve', type:'bool', start:'open', stop:'closed', advanced:true],
            [name:'Voltage', attribute:'voltage', capability:'voltageMeasurement', type:'range', start:0, stop:1000, unitType:'v', unitTypeText:'volts', advanced:true],
            [name:'Window Blind (position)', attribute:'position', capability:'windowShade', type:'range', start:0, stop:100, unitType:'%', unitTypeText:'percent', advanced:true],
            [name:'Window Blind', attribute:'windowBlind', capability:'windowShade', type:'bool', start:'open', stop:'closed', advanced:true],
            [name:'Window Shade (position)', attribute:'position', capability:'windowShade', type:'range', start:0, stop:100, unitType:'%', unitTypeText:'percent', advanced:true],
            [name:'Window Shade', attribute:'windowShade', capability:'windowShade', type:'bool', start:'open', stop:'closed', advanced:true]]
}

// Creates a list of devices capabilities 
// by matching the abilities of any device in the allDevices setting
// against a list of all supported sensor types provided in sensorsMap
// sensorsMap is a list of maps [[attribute: 'motion', name: 'Motion Sensor'], [attribute: 'contact', name: 'Contact Sensor']] etc (with other key:values)
// It could return attribute:name pairs
def getAvailableCapabilitiesList(){
    matchList = [:]
    notMatchList = []

    if(!state['inputDeviceTypeFilterValue']){    // If filtering disabled, add all sensor types
        sensorsMap.each{singleInputDevice ->
            if(matchList.containsKey(singleInputDevice.capability)) return
            matchList[singleInputDevice.capability] = buildAvailableCapabilitiesListEntry(singleInputDevice)
        }
        return returnAvailableCapabilitiesList(matchList)
    }

    allDeviceOptions.each {singleDevice ->
        for(int capabilitiesLoop = 0; capabilitiesLoop < singleDevice.capabilities.size();capabilitiesLoop++){
            if(notMatchList.contains(singleDevice.capabilities[capabilitiesLoop].name)) continue        // Uncapitalizing adds significant processing time, so check notMatch
            capabilityName = singleDevice.capabilities[capabilitiesLoop].name.uncapitalize()
            if(matchList.containsKey(capabilityName)) continue
            sensorsMapEntry = sensorsMap.find{it.capability == capabilityName}
            if(!sensorsMapEntry) {
                notMatchList += singleDevice.capabilities[capabilitiesLoop].name
                continue
            }
            if(!advancedSetup && sensorsMapEntry.advanced) continue
            matchList[capabilityName] = buildAvailableCapabilitiesListEntry(sensorsMapEntry)
        }
    }
    return returnAvailableCapabilitiesList(matchList)
}
def returnAvailableCapabilitiesList(matchList){
    if(!matchList) return
    if(settings['inputDeviceType'] && !matchList.containsKey(settings['inputDeviceType'])) matchList[settings['inputDeviceType']] = sensorsMap.find{it.capability == settings['inputDeviceType']}.name // Add the current input device type (mostly if advanced options changed)
    return matchList.sort { it.value.toLowerCase() }
}
def buildAvailableCapabilitiesListEntry(sensorsMapEntry){
    if(sensorsMapEntry.type == 'bool') return sensorsMapEntry.name + ' (' + sensorsMapEntry.start + '/' + sensorsMapEntry.stop + ')'
    if(sensorsMapEntry.unitType) return sensorsMapEntry.name + ' (' + sensorsMapEntry.unitTypeText + ')'
    if(sensorsMapEntry.type != 'bool' && !sensorsMapEntry.unitType) return sensorsMapEntry.name
}

def getSensorsMapEntry(sensorsMap){
    if(!inputDeviceType) return
    if(!sensorsMap) return
    sensorMapEntry = [:]
    sensorsMap.find{sensorLine->
        if(sensorLine.capability == inputDeviceType) return sensorLine
    }
}

def buildInputDeviceTypeOptionsMap(listMap){
    if(!sensorsMap) return
    newMap = [:]
    listMap.each{capabilityOption->
        sensorsMap.find { it ->
            if (it.capability == capabilityOption) {
                if(settings['advancedSetup'] || it.'advanced') {
                    newMap[it.capability] = it.name
                }
            }
        }
    }
    return newMap
}

def getStartText(){
    if(!sensorMapEntry) return
    if(sensorMapEntry.'type' == 'bool') return 'start (' + sensorMapEntry.'start' + ')'
    return 'start'
}

def getStopText(){
    if(!sensorMapEntry) return
    if(sensorMapEntry.'type' == 'bool') return 'stop (' + sensorMapEntry.'stop' + ')'
    return 'stop'

}

// Gets count by attribute (ie active)
def getSensorCount(){
    if(!inputDevice) return        // Can't be settings because... Hubitat is retarded and doesn't update the settings variable with app.updateSettings
    if(!sensorMapEntry && !atomicState.sensorMapEntry) return
    if(atomicState.sensorMapEntry && !sensorMapEntry) sensorMapEntry = atomicState.sensorMapEntry
    count = 0

    settings['inputDevice'].each{singleInputDevice->
        attributeString = 'current' + sensorMapEntry.'attribute'.capitalize()
        if(checkDeviceAbility(singleInputDevice) && !(settings['comparisonDeviceId'] && settings['comparisonDeviceId'].contains(singleInputDevice.id.toString()))) count++
    }
    return count
}

def checkDeviceAbility(singleDevice){
    if(!singleDevice) return false
    if(!sensorMapEntry.'attribute') return false
    attributeString = 'current' + sensorMapEntry.'attribute'.capitalize()
    if(singleDevice?."${attributeString}" != null) return true
}

def getInputDeviceSensorAverage(sensorCount){
    if(!sensorMapEntry && !atomicState.sensorMapEntry) return
    if(!inputDevice) return        // Can't be settings because... Hubitat is retarded and doesn't update the settings variable with app.updateSettings
    if(sensorCount == 0) return

    if(atomicState.sensorMapEntry && !sensorMapEntry) sensorMapEntry = atomicState.sensorMapEntry
    if(sensorMapEntry.'type' == 'bool') return
    total = 0
    attributeString = 'current' + sensorMapEntry.'attribute'.capitalize()
    
    settings['inputDevice'].each{singleInputDevice->
        if(!(settings['comparisonDeviceId'] && settings['comparisonDeviceId'].contains(singleInputDevice.id.toString()))) {
            if(checkDeviceAbility(singleInputDevice)) total += singleInputDevice."${attributeString}"
        }
    }
    return (total / sensorCount)
}

def getComparisonSensorAverage(){
    if(!sensorMapEntry && !atomicState.sensorMapEntry) return
    if(!settings['comparisonDevice']) return

    if(atomicState.sensorMapEntry && !sensorMapEntry) sensorMapEntry = atomicState.sensorMapEntry
    if(sensorMapEntry.'type' == 'bool') return
    total = 0
    attributeString = 'current' + sensorMapEntry.'attribute'.capitalize()
    settings['comparisonDevice'].each{singleComparisonDevice->
        total += singleComparisonDevice."${attributeString}"
    }
    return (total / settings['comparisonDevice'].size())
}

def getDirectionForward(){
    if(settings['direction']) return 'over'
    return 'under'
}

def getDirectionReverse(){
    if(settings['direction']) return 'under'
    return 'over'
}

def getDirectionForward2(){
    if(settings['direction']) return 'increase'
    return 'decrease'
}

def getDirectionReverse2(){
    if(settings['direction']) return 'decrease'
    return 'increase'
}

def getMinutesError(value){
    if(!value) return
    if(value == 0) return
    if(value > 1440) return 'Maximum minutes is 1,440 (24 hours).'
    if(value < 1) return 'Minimum minutes is 1.'
}

def getPlainAction(action){
    if(!action) return 'perform action'
    if(action == 'none') return 'do nothing'
    if(action == 'on') return 'turn on'
    if(action == 'off') return 'turn off'
    if(action == 'toggle') return 'toggle'
    if(action == 'resume') return 'resume schedule'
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

def installed() {
    putLog(1362, 'trace', 'Installed')
    app.updateLabel(parent.appendChildAppTitle(app.getLabel(), 'Sensor'))
    initialize()
}

def updated() {
    putLog(1368, 'trace', 'Updated')
    app.updateLabel(parent.appendChildAppTitle(app.getLabel(), 'Sensor'))
    unsubscribe()
    initialize()
}

def initialize() {
    putLog(1375, 'trace', '^ initialize ^')
    thisAppType = 'sensor'
    
	unschedule()        // Reset here or in updated? Would installed also do updated?
    atomicState.remove('routineStartTime')
    atomicState.remove('routineStopTime')
    atomicState.remove('levelAtRoutineStart')
    atomicState.remove('startTimestamp')
    atomicState.remove('stopTimestamp')
    atomicState.remove('startDelayActive')
    atomicState.remove('priorSensorValue')
    atomicState.remove('sensorHistory') // Needs to be removed if changing the number of sensors

    sensorsMap = buildSensorMap()
    atomicState.sensorMapEntry = getSensorsMapEntry(sensorsMap)
    
    setEnvironmentActive()
    processDates()
    setScheduleTime()
    setScheduleProcessDates()
    subscribeDevices()

    if(settings['levelDelta']) {
        if(settings['relativeMinutes']) atomicState.relativeMinutes = settings['relativeMinutes']
        if(!settings['relativeMinutes']) atomicState.relativeMinutes = 5
    }
    
    putLog(1402, 'trace', '¬ initialize ¬')
}

// Somewhat duplicated in handleScheduleStart and handleScheduleStop
def handleSensorUpdate(event) {
    putLog(1407, 'info', '^ handleSensorUpdate ^')
    thisAppType = 'sensor'
    
    if(!getEnvironmentActive()) {
        putLog(1411,'trace', 'Environment conditions not met, exiting')
        return
    }
    getScheduleTime()
    if(!parent.checkNowBetweenTimes(ttime['start']['time'], ttime['stop']['time'], app.label)) {
        putLog(1416,'trace', 'Not within scheduled time, exiting')
        return
    }

    if(!atomicState.sensorMapEntry?.'type') {
        putLog(1421, 'error', 'No sensor type defined, which means the setup is somehow incorrect. Try resaving it.')
        return
    }
    
    if(settings['comparisonDeviceId'] && settings['comparisonDeviceId'].contains(event.device.id.toString())) return    // Should this be ==, not contains?
    unschedule('handleScheduleStart')
    unschedule('handleScheduleStop')

    if(atomicState.sensorMapEntry.'type' == 'range'){
        if(!state['averageButtonValue']) atomicState.sensorAverage = getInputDeviceSensorAverage(getSensorCount() as BigDecimal)
        if(state['averageButtonValue']) atomicState.sensorAverage = event.value as BigDecimal
        updateSensorDeltaArray(event.device.id)
        if(settings['comparisonDevice']) atomicState.comparisonSensorAverage = getComparisonSensorAverage()
    }
    
    startConditionsMet = checkStartOrStopCondititions(event.device, 'start')
    stopConditionsMet = checkStartOrStopCondititions(event.device, 'stop')

    if(startConditionsMet && stopConditionsMet) {
        if(atomicState.routineStartTime) startConditionsMet = false // What are we doing here?
        if(!atomicState.routineStartTime) stopConditionsMet = false
    }
    
    if(startConditionsMet) {
        putLog(1445, 'trace', 'Start conditions met.')
        performStart(event.device.id, event.value)
    }
    if(stopConditionsMet) {
        putLog(1449, 'trace', 'Stop conditions met.')
        performStop(event.device.id)
    }
    
    putLog(1453, 'info', '¬ handleSensorUpdate ¬')
}

// With start, returns true to start, false to not start
// With stop, returns false to stop, true to not stop

// Needs to make it only stop with the same condition that started it, if not multipleOptionsButtonValue
def checkStartOrStopCondititions(singleInputDevice, startType){
    if(!singleInputDevice) return    // log error
    levelValue = singleInputDevice.('current' + atomicState.sensorMapEntry.'attribute'.capitalize())
    if(atomicState.sensorMapEntry.'attribute' == 'switch'){
        if(settings['ignoreScheduleChanges']){
            if(parent.getDeviceLastChangedAppType(singleInputDevice.id, app.label) == 'time') return false
        }
        if(settings['ignorePicoChanges']){
            if(parent.getDeviceLastChangedAppType(singleInputDevice.id, app.label) == 'pico') return false
        }
        if(settings['ignoreMagicCubeChanges']){
            if(parent.getDeviceLastChangedAppType(singleInputDevice.id, app.label) == 'cube') return false
        }
    }
    if(atomicState.sensorMapEntry.'type' == 'bool') {
        if(levelValue == atomicState.sensorMapEntry."${startType}") return true
        return false
    }

    if(startType == 'start'){
        if(state['multipleOptionsButtonValue']){ 		// AND (with start)
            if(!checkThresholdValue(startType)) return false
            if(!checkDeltaValue(singleInputDevice.id, startType, levelValue)) return false
            if(!checkControlValue(startType)) return false
            return true
        }
        if(checkThresholdValue(startType)) return true		//OR (with start)
        if(checkDeltaValue(singleInputDevice.id, startType, levelValue)) return true
        if(checkControlValue(startType)) return true
        return false
    }

    def conditions = 0
    def conditionsMet = 0
    if(settings['levelThreshold'] != null){
        conditions++
        if(checkThresholdValue('stop')) conditionsMet++
    }
    if(settings['levelDelta']){
        conditions++
        if(checkDeltaValue(singleInputDevice.id, 'stop', levelValue)) conditionsMet++
    }
    if(settings['levelComparison']){
        conditions++
        if(checkControlValue('stop')) conditionsMet++
    }
    if(!conditions) return false
    if(conditions == conditionsMet) return true
    return false
}
def checkThresholdValue(startType){
    if(state['multipleOptionsButtonValue'] && settings['levelThreshold'] == null) return true
    
    if(settings['levelThreshold'] == null) return false
    if(atomicState.sensorAverage == null) return false

    def returnValue = false
    
    if(settings['direction'] && atomicState.sensorAverage > settings['levelThreshold']) returnValue = true
    if(!settings['direction'] && atomicState.sensorAverage < settings['levelThreshold']) returnValue = true
    if(startType == 'start') return returnValue
    if(startType == 'stop') return !returnValue
}
def checkDeltaValue(singleInputDeviceId, startType, levelValue){
    if(state['multipleOptionsButtonValue'] && !settings['levelDelta']) return true
    if(!settings['levelDelta']) return false
    if(levelValue == null) return false
    
    if(startType == 'stop'){
        if(atomicState.levelAtRoutineStart == null) return false
        def tolerance = settings['levelDelta'] / 10        // 10% tolerance - should be in CONST settings? Or allow achanging?
// Need to add fudge factor for Delta - if goes up 10 degrees, stop after lowering it 8
        if(settings['direction'] && levelValue <= atomicState.levelAtRoutineStart + tolerance) return true
        if(!settings['direction'] && levelValue >= atomicState.levelAtRoutineStart - tolerance) return true
        return false
    }
    //if startType == 'start'
    if(!atomicState.relativeMinutes) return
    if(atomicState.sensorAverage == null) return
    startDelta = false
    if(state['averageButtonValue'] && settings['inputDevice'].size() > 1) sensorChangeList = atomicState.sensorHistory[singleInputDeviceId]
    if(!state['averageButtonValue'] || settings['inputDevice'].size() == 1) sensorChangeList = atomicState.sensorHistory
    
    if(!sensorChangeList) return

    def returnValue = false
    sensorChangeList.reverseEach{
        if(!returnValue){
            if(settings['direction']) difference = atomicState.sensorAverage - it.value['sensor']
            if(!settings['direction']) difference = it.value['sensor'] - atomicState.sensorAverage
            if(difference > settings['levelDelta']){
                atomicState.priorSensorValue = it.value['sensor']
                returnValue = true
            }
        }
    }
    if(returnValue){
        if(state['averageButtonValue'] && settings['inputDevice'].size() > 1) {
            newArray = atomicState.sensorHistory
            newArray.remove(singleInputDeviceId)
            atomicState.sensorHistory = newArray        // Convoluted bullshit because Hubitat doesn't properly support dictionaries in state variables
        }
        if(!state['averageButtonValue'] || settings['inputDevice'].size() == 1) atomicState.remove('sensorHistory')
    }
    return returnValue
}
def checkControlValue(startType){
    if(state['multipleOptionsButtonValue'] && !settings['levelComparison']) return true
    if(!settings['levelComparison']) return false
    
    def returnValue = false 
    if(settings['direction'] && atomicState.sensorAverage > atomicState.comparisonSensorAverage + settings['levelComparison']) returnValue = true
    if(!settings['direction'] && atomicState.sensorAverage < atomicState.comparisonSensorAverage - settings['levelComparison']) returnValue = true
    if(startType == 'start') return returnValue
    if(startType == 'stop') return !returnValue
}
def performStart(singleInputDeviceId, levelValue){
    if(!getEnvironmentActive()) return
// Need to have Pico/MagicCube override sensors
    if(!atomicState.sensorMapEntry) return       // log error...?
    if(!checkMinimumWaitTime()){
        scheduleMinimumWaitTime(singleInputDeviceId)
        return
    }

    unschedule('performStopActions')
    if(atomicState.routineStartTime) return
    atomicState.routineStartTime = now()
    if(atomicState.sensorMapEntry.'type' == 'range' && settings['levelDelta']) {
        def levelAtRoutineStart = levelValue as BigDecimal
        if(atomicState.priorSensorValue != null) levelAtRoutineStart = atomicState.priorSensorValue
        atomicState.levelAtRoutineStart = levelAtRoutineStart
    }
    
    if(!scheduleDelay(singleInputDeviceId, 'start')) performStartActions(singleInputDeviceId)
}
// Called from performStart and scheduleDelay
// Scheduled function

// Need to fix start actions and stop actions to mimic pico and groovy code
// Not rely on parent for maps, exit loops faster, and support the action actionMap items
def performStartActions(singleInputDeviceId){
    putLog(1602, 'info', '^ performStartActions')
    if(!atomicState.routineStartTime) return
    scheduleMaximumRunTime(singleInputDeviceId)
    unschedule('performStopActions')
    atomicState.remove('routineStopTime')
// Notifications
    if(settings['startMode']) parent.changeMode(settings['startMode'], app.label)
    
    def nonScheduleMap = ''
    nonScheduleMap = buildAllLevelMaps('start')
    parent.mergeMapToTableMulti(settings['outputDevice'], 'nonSchedule', nonScheduleMap, app.label)
    def logMessage = ''
    settings['outputDevice'].each{singleOutputDevice->
        stateValue = performToggle(singleOutputDevice, settings['startAction'])
        parent.mergeMapToTableSingle(singleOutputDevice, 'state', stateValue, app.label)
        if(stateValue) {
            if(logMessage) logMessage += ', '
            if(stateValue) logMessage += '[' + singleOutputDevice + '] ' + stateValue
        }
    }
    parent.setDeviceMulti(settings['outputDevice'], 'sensor', app.id, app.label)
    if(nonScheduleMap){
        if(logMessage) logMessage += ', '
        logMessage += nonScheduleMap
    }
    
    if(settings['startAction'] == 'resume')  {
        putLog(1629, 'trace', settings['outputDevice'] + ' attempting schedule resume')
        parent.resumeDeviceScheduleMulti(settings['outputDevice'], app.label)
    }

    if(logMessage) putLog(1633, 'trace', 'Applying the following changes: ' + logMessage)
    putLog(1634, 'info', '¬ performStartActions ¬')
}

// Called from scheduleMaximumRunTime?
def performStop(singleInputDeviceId){
    if(!atomicState.routineStartTime) return        // Leave this for when scheduled (if it changes prior to schedule triggering)

    if(!checkMinimumRunTime()){
        scheduleMinimumRunTime(singleInputDeviceId)
        return
    }
    if(!scheduleDelay(singleInputDeviceId, 'stop')) performStopActions()
}
// Called from performStop and scheduleDelay
// Scheduled function
def performStopActions(levelValue = ''){        // levelValue is sent by scheduleDelay (for compatibility with 'start')
    putLog(1650, 'info', '^ performStopActions')
    atomicState.remove('levelAtRoutineStart')
    atomicState.remove('priorSensorValue')
    atomicState.remove('routineStartTime')
    atomicState.remove('stopDelayActive')
    
    unschedule('scheduleDelay')
    unschedule('performStartActions')
    atomicState.routineStopTime = now()
// Notifications
    if(settings['stopMode']) parent.changeMode(settings['stopMode'], app.label)
    
    def nonScheduleMap = ''
    nonScheduleMap = buildAllLevelMaps('stop')
    parent.mergeMapToTableMulti(settings['outputDevice'], 'nonSchedule', nonScheduleMap, app.label)
    def logMessage = ''
    settings['outputDevice'].each{singleOutputDevice->
        stateValue = performToggle(singleOutputDevice, settings['stopAction'])
        parent.mergeMapToTableSingle(singleOutputDevice, 'state', stateValue, app.label)
        if(stateValue) {
            if(logMessage) logMessage += ', '
            if(stateValue) logMessage += '[' + singleOutputDevice + '] ' + stateValue
        }
    }
    parent.setDeviceMulti(settings['outputDevice'], 'sensor', app.id, app.label)
    
    if(settings['stopAction'] == 'resume')  {
        putLog(1677, 'trace', settings['outputDevice'] + ' attempting schedule resume')
        parent.resumeDeviceScheduleMulti(settings['outputDevice'], app.label)
        return
    }
    if(nonScheduleMap){
        if(logMessage) logMessage += ', '
        logMessage += nonScheduleMap
    }
    if(logMessage) putLog(1685, 'trace', 'Applying the following changes: ' + logMessage)
    putLog(1686, 'info', '¬ performStopActions ¬')
}

def buildAllLevelMaps(startType){
    brightnessMap = getLevelMap('brightness', startType)
    colorMap = getColorMap(startType)
    colorTemperatureMap = getLevelMap('colorTemperature', startType)
    return parent.combineMaps(brightnessMap, colorMap, colorTemperatureMap, '', '', app.label)
}
def getLevelMap(levelType, startType){
    if(!settings[startType + levelType.capitalize() + 'Level']) return
    if(settings[startType + levelType.capitalize() + 'Level'] == 0) return
    return [(levelType):settings[startType + levelType.capitalize() + 'Level']]
}
def getColorMap(startType){
    def colorMap = [:]
    def hueLevel = settings[startType + 'HueLevel']
    def saturationLevel = settings[startType + 'SaturationLevel']
    if(hueLevel) colorMap['hue'] = hueLevel
    if(saturationLevel) colorMap['saturation'] = saturationLevel
    if(!colorMap) return
    return colorMap
}

// Called with minimumWaitTime
def handleScheduleStart(singleInputDeviceId){
    def singleInputDevice = null
    settings['inputDevice'].find{it->
        if(it.id == singleInputDeviceId) singleInputDevice = it
    }
    if(!singleInputDevice) {
        // log error
        return
    }
    
    levelValue = singleInputDevice.('current' + atomicState.sensorMapEntry.'attribute'.capitalize())
    if(!checkStartOrStopCondititions(singleInputDevice, 'start')) return
    performStart(singleInputDeviceId, levelValue)
}
// Called with minimumRunTime (if stop is triggered beforehand) and maximumRunTime
def handleScheduleStop(singleInputDeviceId){
    def singleInputDevice = null
    settings['inputDevice'].find{it->
        if(it.id == singleInputDeviceId) singleInputDevice = it
    }
    if(!singleInputDevice) {
        // log error
        return
    }
    levelValue = singleInputDevice.('current' + atomicState.sensorMapEntry.'attribute'.capitalize())
    if(!checkStartOrStopCondititions(singleInputDevice, 'stop')) return
    performStopActions(levelValue)
}

// Called when output device changes
def handleOutputDeviceStateChange(event) {
    if(parent.checkPriorEvent(event.device.id, 'state', event.value, app.id, app.label)) return
    parent.updateTableCapturedState(event.device, event.value, 'sensor', app.id, app.label)
// What are we doing?
// If the output device is off, why does that suggest the routine isn't running or shouldn't be running, or vice versa?
// Why would the output device changing states change it?
// (Other than leaving the output device off if it's turned off)
// That should only matter if the output device is also the input device.
    //atomicState.routineStartTime = now()
    //if(event.value == 'on') scheduleMaximumRunTime(event.device.id)
}

def updateSensorDeltaArray(singleInputDeviceId){
    if(!singleInputDeviceId) return
    backupArray = [:]
    def sensorHistory = [:]
    def earliestTime = null
    def earliestValue = null
    if(!settings['levelDelta']) {
        atomicState.remove('sensorHistory')
        return
    }
    if(state['averageButtonValue'] && settings['inputDevice'].size() > 1) {
        if(!atomicState.sensorHistory) atomicState.sensorHistory = [:]
        if(atomicState.sensorHistory[singleInputDeviceId]) sensorHistory = atomicState.sensorHistory[singleInputDeviceId]
    }
    if(!state['averageButtonValue'] || settings['inputDevice'].size() == 1) sensorHistory = atomicState.sensorHistory

    itemCount = 0
    newArray = [:]
    timeLimit = now() - (atomicState.relativeMinutes * parent.CONSTMinuteInMilli())
    sensorHistory.each{
        if(it.value.time > timeLimit) {
            itemCount++
            newArray[itemCount]  = [time:it.value.time, sensor:it.value.sensor]
        }
        if(it.value.time <= timeLimit) {
            if(!earliestTime) {
                earliestTime =  it.value.time
                earliestValue = it.value.sensor
            } 
            if(earliestTime && earliestTime  < it.value.time)  {
                earliestTime =  it.value.time
                earliestValue = it.value.sensor
            }
        }
    }
    if(earliestValue != null){
        if(!itemCount) itemCount = 0
        itemCount++
            newArray[itemCount] = [time:earliestTime, sensor:earliestValue]
    }
    itemCount++
    newArray[itemCount] = [time:now(), sensor:atomicState.sensorAverage]
    if(state['averageButtonValue'] && settings['inputDevice'].size() > 1) {
        if(atomicState.sensorHistory) backupArray = atomicState.sensorHistory
        backupArray[singleInputDeviceId] = newArray
        atomicState.sensorHistory = backupArray        // Convoluted bullshit because Hubitat doesn't properly support dictionaries in state variables
    }
    if(!state['averageButtonValue'] || settings['inputDevice'].size() == 1) atomicState.sensorHistory = newArray
}

def checkMinimumRunTime(){
    if(!settings['runTimeMinimum']) return true
    if(!atomicState.routineStartTime) return true //??
    if((now() - atomicState.routineStartTime) > settings['runTimeMinimum'] * parent.CONSTMinuteInMilli()) return true
}

// Minimum wait is cooldown period to (re)start - uses runTimeMinimum
def checkMinimumWaitTime(){
// Need a way to check is already set
    if(!settings['runTimeMinimum']) return true
    if(!atomicState.routineStopTime) return true
    
    elapsedTime = now() - atomicState.routineStopTime

    if(elapsedTime < settings['runTimeMinimum'] * parent.CONSTMinuteInMilli()) return
    putLog(1818, 'trace', 'Minimum wait time exceeded.')
    return true
}

// Schedule to turn off immdiately when timer ends
def scheduleMaximumRunTime(singleInputDeviceId){
    if(!settings['runTimeMaximum']) return
    if(!atomicState.routineStartTime) return
    unschedule('performStop')
    
    timeMillis = (atomicState.routineStartTime + (settings['runTimeMaximum'] * parent.CONSTMinuteInMilli())) - now()
    putLog(1829, 'trace', 'Scheduled off in ' + timeMillis + 'ms as max runtime')
    setScheduleEvent(timeMillis, '', 'performStop', singleInputDeviceId, true)
}

// Schedule to check if should stop when timer expires (rather than wait for a sensor update)
def scheduleMinimumRunTime(singleInputDeviceId){
    if(!settings['runTimeMinimum']) return true
    unschedule('handleScheduleStop')
    
    timeMillis = (atomicState.routineStartTime + (settings['runTimeMinimum'] * parent.CONSTMinuteInMilli())) - now()
    if(timeMillis < 0) return true
    setScheduleEvent(timeMillis, '', 'handleScheduleStop', singleInputDeviceId, true)
}

// Schedule to check if should (re)start when timer expires (rather than wait for a sensor update)
// Just reinitialize? Do we need averages from prior to a wait time?
def scheduleMinimumWaitTime(singleInputDeviceId){
    if(!atomicState.routineStopTime) return
    if(!settings['runTimeMinimum']) return true
    unschedule('handleScheduleStop')    // ?? Not 100% sure on this
    
    timeMillis = (atomicState.routineStopTime + (settings['runTimeMinimum'] * parent.CONSTMinuteInMilli())) - now()
    if(timeMillis < 0) return true

    setScheduleEvent(timeMillis, '', 'handleScheduleStart', singleInputDeviceId, true)
}

def scheduleDelay(singleInputDeviceId, startType){
    if(!settings[startType + 'Delay']) return
    timeMillis = settings[startType + 'Delay'] * parent.CONSTMinuteInMilli()
    if(startType == 'start') setScheduleEvent(timeMillis, '', 'perform' + startType.capitalize() + 'Actions', singleInputDeviceId, true)
    if(settings['startDelay'] == settings['stopDelay']) timeMillis += 500        // Add delay for if start and stop trigger at the same "minute"
    if(startType == 'stop') setScheduleEvent(timeMillis, '', 'perform' + startType.capitalize() + 'Actions', singleInputDeviceId, true)
    putLog(1862, 'trace', 'Delaying ' + startType + ' action ' + settings[startType + 'Delay'] + ' minutes')
    atomicState[startType + 'DelayActive'] = true
    return true
}

def refreshScheduleTime(){        // Entry point for the nightly job (a scheduled call starts with no thisAppType)
    thisAppType = 'sensor'
    setScheduleTime()
}

def subscribeDevices(){
    unsubscribe()
    if(atomicState.sensorMapEntry.'type' == 'bool') {
        subscribe(settings['inputDevice'], atomicState.sensorMapEntry.'attribute' + '.' + atomicState.sensorMapEntry.'start', handleSensorUpdate)
        subscribe(settings['inputDevice'], atomicState.sensorMapEntry.'attribute' + '.' + atomicState.sensorMapEntry.'stop', handleSensorUpdate)
    }
    if(atomicState.sensorMapEntry.'type' == 'range') subscribe(settings['inputDevice'], atomicState.sensorMapEntry.'attribute', handleSensorUpdate)
    subscribe(settings['outputDevice'], 'switch', handleOutputDeviceStateChange)
    subscribe(location, 'mode', setEnvironmentActive)
    subscribe(settings['ifPersonHome'], 'presence', setEnvironmentActive)
    subscribe(settings['ifPersonNotHome'], 'presence', setEnvironmentActive)
    //subscribe(location, 'systemStart', handleSystemBoot)
    //subscribe(location, 'timeZone', handleTimezone)
    return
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
    
    setEnvironmentActive()      // Not really needed here once all apps are initialized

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
    putLog(2984, 'trace', 'Scheduled updating days, include dates and/or exclude dates for next year: ' + nextYearTimestamp)
}

// This needs to be removed and put in "common" functions
// parent call and call back to child is too much to do just this 
def setScheduleEvent(timeMillis = 0, timeValue = '', functionName, parameters, overwrite = false){
    // noPerformDisableCheck is reversed, so that null does not equal False
    // true = not check, False = check
    if(!timeMillis && !timeValue) {
        putLog(2993, 'error', 'Failed to set schedule for ' + functionName + '.)')
        return
    }
    if(!parameters) parameters = ''
    if(timeMillis && timeMillis < 0) {
        putLog(2998, 'warn', 'setScheduleEvent given negative timeMillis (' + functionName + ' timeMillis = ' + timeMillis + ')')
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
