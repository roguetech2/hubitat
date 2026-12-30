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
*  Name: Master - MagicCube
*  Source: https://github.com/roguetech2/hubitat/edit/master/Master%20-%20MagicCube.groovy
*  Version: 0.4.3.2
* 
***********************************************************************************************************************/

// TO-DO: Allow actions per side (rather than flip90 or flip180)
// TO-DO: Allow selecting rooms??
// TO-DO: Add support for Hubitat Package Manager? https://community.hubitat.com/t/beta-hubitat-package-manager/38016
// added parent.storeCubeSide(singleDevice, buttonNumber, app.id)
definition(
    name: 'Master - MagicCube',
    namespace: 'master',
    author: 'roguetech',
    description: 'MagicCubes',
    parent: 'master:Master',
    category: 'Convenience',
    importUrl: 'https://raw.githubusercontent.com/roguetech2/hubitat/master/Master%20-%20MagicCube.groovy',
    iconUrl: 'http://cdn.device-icons.smartthings.com/Lighting/light13-icn@2x.png',
    iconX2Url: 'http://cdn.device-icons.smartthings.com/Lighting/light13-icn@2x.png'
)

// logLevel sets number of log messages
// 0 for none
// 1 for errors only
// 2 for warnings + errors
// 3 for info + errors + warnings
// 4 for trace + info + errors + warnings
// 5 for debug + trace + info + errors + warnings
// 6 for UI field labels + debug + trace + info + errors + warnings
def getLogLevel(){
    return 3
}

preferences {
    if(!settings) settings = [:]

    thisAppType = 'cube'
    thisDescription = 'MagicCube'        // Used with schedule, people, ifMode
    setUILinks()

    buttonMap = buildButtonMap()
    actionMap = buildActionMap(thisAppType)
    resetDevices()

    ttime = [:]		//Complete is all fields entered, valid is complete with all fields valid, time is actual time
    ttime['start'] = [:]
    ttime['stop'] = [:]
    ttime['start']['dateTime'] = getBaseTime('start')
    ttime['start']['valid'] = checkTimeValid('start')
    ttime['stop']['dateTime'] = getBaseTime('stop')
    ttime['stop']['valid'] = checkTimeValid('stop')

    anyErrors = checkAnyErrors()
    install = formComplete()

    page(name: 'setup', install: install, uninstall: true) {
        if(!app.label){
            section(){
                displayNameOption()
            }
        }
        if(app.label){
            allDeviceOptions = parent.getDeviceList()
            inputDeviceOptions = inputDeviceOptionProcessParentDeviceList('pushableButton')

            if(allDeviceOptions && !inputDeviceOptions) {
                section(){
                    displayOutputMessages('error', 'You don\'t have any MagicCube devices selected in the Master app. Update the device selection in the Master app to include MagicCube(s).')
                    displayOutputMessages('info', 'MagicCube devices are identified by having a "sideUp" setting. If you have a MagicCube installed, check the device status page under "Current States" (right side). If there is no "sideUp" value, and it\'s a new MagicCube, try flipping it (then refresh this page). Otherwise, check to make sure the driver is "Aqara Cube T1 Pro".') 
                }
            }

            section(){
                displayNameOption()
                displayInputDeviceOption()
                displayAdvancedOption()
                displayOutputDeviceOption()
                displayCustomActionsOption()
            }
            displayDefineActions()
            displayCustomizeActionsAndDevices()
            displayDimmingProgressionOption()
            displayScheduleSection()
            displayPeopleOption()
            displayIfModeOption()
        }
    }
}

def formComplete(){
    if(!app.label) return false
    if(!inputDevice) return false
    if(!outputDevice) return false
    if(!checkAnyDeviceSet()) return false

    if(!ttime['start']['valid']) return false
    if(!ttime['stop']['valid']) return false

    if(!validateColor()) return false

    if(compareDeviceLists(settings['ifPersonHome'], settings['ifPersonNotHome'])) return false

    if(!validateDimmingSteps(settings['dimmingProgressionSteps'])) return false

    // Need to validate device conflicts (turning on and off same device)
    if(anyErrors) return false
    return true
}

def validateColor(){
    if(!getParent()) return true
    if(!parent.validateHue(settings['startHueLevel'])) return false
    if(!parent.validateHue(settings['stopHueLevel'])) return false
    if(!parent.validateSaturation(settings['startSaturationLevel'])) return false
    if(!parent.validateSaturation(settings['stopSaturationLevel'])) return false
    return true
}
def validateDimmingSteps(value){
    if(!value) return true
    if(value < 2) return false
    if(value > 50) return false
    return true
}

def checkAnyErrors(){
    if(settings['customActionsSetup'] != 'actionsAndDevices') return false

    fieldOptions = [:]
    actionMap.each{it->
        fieldOptions[it.'action'] = it.'actionText'
    }
    anyErrors = false
    for(int buttonNumber = 1; buttonNumber < buttonMap.size() + 1; buttonNumber++){
        if(!checkIfShowButton(buttonNumber)) continue

        actionMap.each{actionMapItem->
        //actionMap.any{it->
            if(!anyErrors) anyErrors = displayCustomizeActionsAndDevicesErrors(buttonNumber, fieldOptions, actionMapItem.'action')
        }
        if(anyErrors) break
    }
    return anyErrors
}

def inputDeviceOptionProcessParentDeviceListMatch(singleDevice){
            if(singleDevice.hasAttribute('sideUp')) return true
}


def displayCustomActionsOption(){
    if(!settings['inputDevice']) return
    if(!settings['outputDevice']) return
    if(anyErrors) return
    fieldName = 'customActionsSetup'
    options = ['actions':'Assign action and devices to each button','actionsAndDevices':'Customize actions and devices for each button']
    if(settings['outputDevice'].size() == 1 && settings[fieldName] != 'actionsAndDevices') {
        app.updateSetting('customActionsSetup', [type: 'enum', value: 'actions'])
        return
    }
    displayCustomActionsOptionComplete(fieldName, options)
    displayCustomActionsOptionIncomplete(fieldName, options)
    devicesText = 'device'
    if(settings['outputDevice'].size() > 1) devicesText = 'devices'
    if(settings['customActionsSetup'] == 'actions' && settings['outputDevice'].size() == 1) displayOutputMessages('info', 'This option allows setting what each button does.')
    if(settings['customActionsSetup'] == 'actions' && settings['outputDevice'].size() > 1) displayOutputMessages('info', 'This option allows setting what each button does, then assign ' + devicesText + ' to it.')
    if(settings['customActionsSetup'] == 'actionsAndDevices') displayOutputMessages('info', 'This option allows setting what each button does, and which devices for each button/action.')
}
def displayCustomActionsOptionComplete(fieldName, options){
    if(!settings[fieldName]) return
    fieldTitle = 'Selection type:'
    displaySelectField(fieldName, fieldTitle, options, false, true)
}
def displayCustomActionsOptionIncomplete(fieldName, options){
    if(settings[fieldName]) return
    fieldTitle = 'Select how to assign devices and buttons actions:'
    displaySelectField(fieldName, fieldTitle, options, false, true)
}

def displayDefineActions(){
    if(settings['customActionsSetup'] != 'actions') return
    if(!settings['inputDevice']) return
    if(!settings['outputDevice']) return
    section(hideable: true, hidden: false, 'Button actions: ' + getDefineActionsSectionTitle()) {
        if(settings['outputDevice'].size() > 1){
            warningValue = getDefineActionsWarningValue()
            if(warningValue) displayOutputMessages('warning', 'Select the device(s) for ' + warningValue + '.')
            if(!checkAnyDeviceSet()) {
                if(!warningValue) {
                    displayOutputMessages('info', ['If you want assign different actions to individual buttons, select "Customize actions and devices for each button" as Selection Type.',
                    			'Select the button action, then select device(s).'])
                }
            }
        }
        def infoText = ''
        for(int buttonNumber = 1; buttonNumber < buttonMap.size() + 1; buttonNumber++){
            if(!checkIfShowButton(buttonNumber)) continue
            if(!settings['button_' + buttonNumber]) continue
            if(settings['button_' + buttonNumber] != 'color' && settings['button_' + buttonNumber] != 'cycleColor') {
                app.removeSetting('button_' + buttonNumber + '_color')
                app.removeSetting('button_' + buttonNumber + '_cycleColor_count')
                continue
            }
            if(settings['button_' + buttonNumber] == 'color' && !settings['button_' + buttonNumber + '_color']) infoText = 'Use the color picker to select what color. Note that the brightness value will not be used, only hue and saturation. (Default red.)'
            if(settings['button_' + buttonNumber] == 'cycleColor' && !settings['button_' + buttonNumber + '_cycleColor_count']) infoText = 'Enter the number of colors to cycle through (default is 6 for primary and secondary colors). Note that saturation will be 100%, and brightness based on defaults.'
            displayOutputMessages('info', infoText)
            if(infoText) break
        }
        for(int buttonNumber = 1; buttonNumber < buttonMap.size() + 1; buttonNumber++){
            if(!checkIfShowButton(buttonNumber)) continue
            displayDefineActionsButton(buttonNumber)
        }
        if(!settings['advancedSetup']) displayOutputMessages('info', 'Select Advanced Setup for more options.')
    }
}
def getDefineActionsWarningValue(){
    returnValue = ''
    for(int buttonNumber = 1; buttonNumber < buttonMap.size() + 1; buttonNumber++){
        if(returnValue) continue
        if(settings['button_' + buttonNumber] && !settings['button_' + buttonNumber + '_' + settings['button_' + buttonNumber]]){
            actionMap.find{it->
                if(it.'action' == settings['button_' + buttonNumber]){
                    returnValue = it.'description'
                }
            }
        }
    }
    return returnValue
}
def getDefineActionsSectionTitle(){
    sectionTitle = ''
    for(int buttonNumber = 1; buttonNumber < buttonMap.size() + 1; buttonNumber++){
        if(!checkIfShowButton(buttonNumber)) continue
        if(!settings['button_' + buttonNumber]) continue
        if(sectionTitle) sectionTitle += '\n'
        //sectionTitle += buttonMap[i]['fullName'] + ': ' + getActionFromButtonNumber(i)['descriptionActive'] + ''
        actionMap.find{it->
            if(it.'action' == settings['button_' + buttonNumber]) actionText = it.'descriptionActive'
        }
        sectionDevice = settings['button_' + buttonNumber + '_' + settings['button_' + buttonNumber]]
        sectionTitle += buttonMap[buttonNumber - 1]['fullName'].capitalize() + ': ' + actionText.capitalize() + ' ' + sectionDevice
    }
    if(!sectionTitle) sectionTitle = 'Select device(s) for each/any action:' + expandText
    return sectionTitle
}
def displayDefineActionsButton(buttonNumber){
    fieldName = 'button_' + buttonNumber
    fieldTitle = buttonMap[buttonNumber - 1]['fullName'].capitalize() + ' action:'
    fieldOptions = setActionsPerButton(buttonNumber, settings[fieldName], true)
    width = 12
    if(settings[fieldName] && settings[fieldName] == 'brightness') width = 11
    if(settings[fieldName] && settings[fieldName] == 'colorTemperature') width = 11
    if(settings[fieldName] && settings[fieldName] == 'color') width = 11
    if(settings[fieldName] && settings[fieldName] == 'cycleColor') width = 11
    displaySelectField(fieldName, fieldTitle, fieldOptions, false, false, '', width)
    displayBrightnessOption(buttonNumber, 'brightness')
    displayColorTemperatureOption(buttonNumber, 'colorTemperature')
    displayColorOption(buttonNumber, 'color')
    displayCycleColorOption(buttonNumber, 'cycleColor')
    displayDefineActionsDevice(buttonNumber, fieldOptions) 
}
def displayDefineActionsDevice(buttonNumber, fieldOptions){
    buttonAction = settings['button_' + buttonNumber]
    if(!buttonAction) return
    if(!settings['outputDevice']) return
    actionMap.find{it->
        if(it.'action' == buttonAction) fieldText = it.'description'
    }
    if(settings['outputDevice'].size() == 1) return
    fieldName = 'buttonId_' + buttonNumber + '_' + buttonAction
    fieldTitle = ' '
    if(!settings[fieldName]) fieldTitle = 'Device to ' + fieldText + ':'
    deviceOptions = [:]
    settings['outputDevice'].each{it->
        deviceOptions[it.'id'] = getDeviceName(it)
    }
    newVar = []

    displaySelectField(fieldName, fieldTitle, deviceOptions, true, true)
}

def displayCustomizeActionsAndDevices(){
    if(settings['customActionsSetup'] != 'actionsAndDevices') return
    if(!settings['outputDevice']) return
    if(!settings['inputDevice']) return

    displayCustomizeActionsAndDevicesSections()
}

def displayCustomizeActionsAndDevicesSections() {
    def setErrors = ''

    for(int buttonNumber = 1; buttonNumber < buttonMap.size() + 1; buttonNumber++){
        sectionLabel = ''
        if(!checkIfShowButton(buttonNumber)) continue
        fieldOptions = setActionsPerButton(buttonNumber)
        hidden = true
        if(buttonNumber == 1) hidden = false		// Don't hide flip 90 if empty

        actionMap.each{actionMapItem->
            if(settings['button_' + buttonNumber + '_' + actionMapItem.'action']) {
                if(sectionLabel) sectionLabel += '\n'
                sectionLabel += '  ' + actionMapItem.'descriptionActive'
                if(actionMapItem.'action' == 'brightness' && settings['button_' + buttonNumber + '_brightness_level']) sectionLabel += ' to ' + settings['button_' + buttonNumber + '_brightness_level'] + '%'
                if(actionMapItem.'action' == 'colorTemperature' && settings['button_' + buttonNumber + '_colorTemperature_level']) sectionLabel += ' to ' + settings['button_' + buttonNumber + '_colorTemperature_level'] + 'K'
                sectionLabel += ' ' + settings['button_' + buttonNumber + '_' + actionMapItem.'action']

                setErrors = displayCustomizeActionsAndDevicesErrors(buttonNumber, fieldOptions, actionMapItem.'action')
                if(setErrors) hidden = false

                if(actionMapItem.'action' == 'brightness' && !settings['button_' + buttonNumber + '_brightness_level']) hidden = false
                if(actionMapItem.'action' == 'colorTemperature' && !settings['button_' + buttonNumber + '_colorTemperature_level']) hidden = false
                if(actionMapItem.'action' == 'color' && !settings['button_' + buttonNumber + '_color_code']) hidden = false
                if(actionMapItem.'action' == 'cycleColor' && !settings['button_' + buttonNumber + '_cycleColor_count']) hidden = false
            }
        }
        if(sectionLabel) sectionLabel = '\n' + sectionLabel
        sectionLabel = buttonMap[buttonNumber - 1].'fullName'.capitalize() + expandText + sectionLabel
        section(hideable: true, hidden: hidden, sectionLabel) {
            displayCustomizeActionsAndDevicesButtons(buttonNumber, fieldOptions)
            if(!settings['advancedSetup']) displayOutputMessages('info', 'Select Advanced Setup for more options.')
        }
    }
}
def displayCustomizeActionsAndDevicesButtons(buttonNumber, fieldOptions) {
    deviceOptions = [:]
    settings['outputDevice'].each{it->
        deviceOptions.put([it.'id', getDeviceName(it)])    // This confirmed works
    }
    deviceOptions = deviceOptions.sort()        // If deviceOptions customized per field (removing contradictory ones, or moving selected to top), move to within displayDefineActionsAndDeviceField
    fieldOptions.eachWithIndex{fieldAction, fieldOptionNumber ->
        actionMap.each{it->
            if(it.'action' == fieldAction.key){
                displayDefineActionsAndDeviceField(buttonNumber, it, deviceOptions)
                if(anyErrors) displayOutputMessages('error', displayCustomizeActionsAndDevicesErrors(buttonNumber, fieldOptions, fieldAction.key))
            }
        }
    }
}

def displayDefineActionsAndDeviceField(buttonNumber, actionLine, deviceOptions){
    fieldName = 'buttonId_' + buttonNumber + '_' + actionLine.'action'
    fieldTitle = '<b>' + actionLine.'descriptionActive' + '</b>:'
    if(!settings[fieldName]) fieldTitle = actionLine.'description' + ' <font color="gray">(Select devices)</font>'

    width = 12
    if(settings[fieldName] && actionLine.'action' == 'brightness') width = 11
    if(settings[fieldName] && actionLine.'action' == 'colorTemperature') width = 11
    if(settings[fieldName] && actionLine.'action' == 'color') width = 11
    if(settings[fieldName] && actionLine.'action' == 'cycleColor') width = 11
    displaySelectField(fieldName, fieldTitle, deviceOptions, true, false, '', width)

    displayBrightnessOption(buttonNumber, actionLine.'action')
    displayColorTemperatureOption(buttonNumber, actionLine.'action')
    displayColorOption(buttonNumber, actionLine.'action')
    displayCycleColorOption(buttonNumber, actionLine.'action')
}

def displayCustomizeActionsAndDevicesErrors(buttonNumber, fieldOptions, action){
    if(!fieldOptions) return
    firstActionNumber = fieldOptions.findIndexOf{it.key==action}
    if(firstActionNumber == 0) return
    errorMessage = ''
    firstDeviceName = 'button_' + buttonNumber + '_' + action
    if(!settings[firstDeviceName]) return
    fieldOptions.findAll{it->
        if(it.key == action) return
        secondDeviceName = 'button_' + buttonNumber + '_' + it.key
        if(checkDeviceConflict(settings[firstDeviceName], settings[secondDeviceName], action, it.key)) {
            if(errorMessage) errorMessage += '\n'
            errorMessage += 'Can\'t set the same device to both ' + action + ' and ' + it.key + ' with the same button.'
        }
    }
    return errorMessage
}

def displayBrightnessOption(buttonNumber, buttonAction){
    if(buttonAction != 'brightness') return
    if(!settings['button_' + buttonNumber + '_brightness']) {
        app.removeSetting('button_' + buttonNumber + '_brightness_level')
        return
    }
    if(settings['button_' + buttonNumber + '_brightness_level'] == 0) app.removeSetting('button_' + buttonNumber + '_brightness_level')

    fieldSet = false
    if(settings['button_' + buttonNumber] == buttonAction) fieldSet = true
    if(settings['button_' + buttonNumber + '_' + buttonAction]) fieldSet = true
    if(fieldSet) input name: 'button_' + buttonNumber + '_brightness_level', type: 'number', title:'', width: 1, submitOnChange:true

    infoText = 'Specify brightness level (percentage).'
    if(fieldSet) {
        if(!settings['button_' + buttonNumber + '_brightness_level']) displayOutputMessages('info', infoText)
        if(settings['button_' + buttonNumber + '_brightness_level'] == 0) displayOutputMessages('info', infoText)
    }
}

def displayColorTemperatureOption(buttonNumber, buttonAction){
    if(buttonAction != 'colorTemperature') return
    if(!settings['button_' + buttonNumber + '_colorTemperature']) {
        app.removeSetting('button_' + buttonNumber + '_colorTemperature_level')
        return
    }
    if(settings['button_' + buttonNumber + '_colorTemperature_level'] == 0) app.removeSetting('button_' + buttonNumber + '_colorTemperature_level')

    fieldSet = false
    if(settings['button_' + buttonNumber] == buttonAction) fieldSet = true
    if(settings['button_' + buttonNumber + '_' + buttonAction]) fieldSet = true
    if(fieldSet) input name: 'button_' + buttonNumber + '_colorTemperature_level', type: 'number', title:'', width: 1, submitOnChange:true

    infoText = 'Specify color temperature level (' + parent.CONSTMinimumColorTemperature() + ' to ' + parent.CONSTMaximumColorTemperature() + ', lower is more yellow).'
    if(fieldSet) {
        if(!settings['button_' + buttonNumber + '_colorTemperature_level']) displayOutputMessages('info', infoText)
        if(settings['button_' + buttonNumber + '_colorTemperature_level'] == 0) displayOutputMessages('info', infoText)
    }
}

def displayColorOption(buttonNumber, buttonAction){
    if(buttonAction != 'color') return
    if(!settings['button_' + buttonNumber + '_color']) {
        app.removeSetting('button_' + buttonNumber + '_color_code')
        return
    }
    if(settings['button_' + buttonNumber + '_color_code'] == '#000000') app.removeSetting('button_' + buttonNumber + '_color_code')                                                                                                 
    fieldSet = false
    if(settings['button_' + buttonNumber] == buttonAction) fieldSet = true
    if(settings['button_' + buttonNumber + '_' + buttonAction]) fieldSet = true
    if(fieldSet) input name: 'button_' + buttonNumber + '_color_code', type: 'color', title:'', width: 1, submitOnChange:true
    infoText = 'Use the color picker. If you want a light to be set to a specific color whenever turned on, using scheduler is preferred. Note: If device is already set to color, it will toggle back to white.'
    if(fieldSet) {
        if(!settings['button_' + buttonNumber + '_color_code']) displayOutputMessages('info', infoText)
        if(settings['button_' + buttonNumber + '_color_code'] == '#000000') displayOutputMessages('info', infoText)
    }
}
def displayCycleColorOption(buttonNumber, buttonAction){
    if(buttonAction != 'cycleColor') return
    if(!settings['button_' + buttonNumber + '_cycleColor']) {
        app.removeSetting('button_' + buttonNumber + '_cycleColor_count')
        return
    }
    if(settings['button_' + buttonNumber + '_cycleColor_count'] == 0) app.removeSetting('button_' + buttonNumber + '_cycleColor_count')                                                                                                    
    fieldSet = false
    if(settings['button_' + buttonNumber] == buttonAction) fieldSet = true
    if(settings['button_' + buttonNumber + '_' + buttonAction]) fieldSet = true
    if(fieldSet) input name: 'button_' + buttonNumber + '_cycleColor_count', type: 'number', title:'', width: 1, submitOnChange:true
    infoText = 'Specify the number of colors (ie 3 for primary, 6 for secondary, 12 for tertiary, etc.).'
    if(fieldSet) {
        if(!settings['button_' + buttonNumber + '_cycleColor_count']) displayOutputMessages('info', infoText)
        if(settings['button_' + buttonNumber + '_cycleColor_count'] == 0) displayOutputMessages('info', infoText)
    }
}
def displayDimmingProgressionOption(){
    if(!settings['advancedSetup']) return
    if(!checkAnyDeviceSet()) return
    if(anyErrors) return
    dimmingSet = false
    if(customActionsSetup == 'actions' || customActionsSetup == 'actionsAndDevices'){
        for(int buttonNumber = 1; buttonNumber < buttonMap.size() + 1; buttonNumber++){

// Replace with actionMap type = 'dim'
            if(settings['button_' + buttonNumber] == 'brighten') dimmingSet = true
            if(settings['button_' + buttonNumber + '_brighten']) dimmingSet = true
            if(settings['button_' + buttonNumber] == 'dim') dimmingSet = true
            if(settings['button_' + buttonNumber + '_dim']) dimmingSet = true
        }
    }
    if(!dimmingSet) return
    sectionTitle = 'Click to set dimming steps (Optional)'
    if(settings['dimmingProgressionSteps']) sectionTitle = 'Dimming steps: ' + settings['dimmingProgressionSteps']
    if(!sectionTitle) sectionTitle = '<b>Set dimming steps:</b>'

    section(hideable: true, hidden: true, sectionTitle + expandText) {
        infoTip = 'Number of steps it takes to brighten (or dim) from 1 to 100%.'
        def errorMessage = []
        def warningMessage = []
        if(!settings['dimmingProgressionSteps']) infoTip = 'This is the number cube actions it takes to brighten (or dim) from 1 to 100% brightness. Recommended between 8 and 15.'
        if(settings['dimmingProgressionSteps'] > 50) errorMessage += 'Maximum dimming steps is 50.'
        if(settings['dimmingProgressionSteps'] > 25) warningMessage += 'Really recommend a smaller number.'
        if(settings['dimmingProgressionSteps'] && settings['dimmingProgressionSteps'] < 2) errorMessage += 'Must be at least 2.'
        if(settings['dimmingProgressionSteps'] && settings['dimmingProgressionSteps'] < 3) warningMessage += 'Really recommend a larger number.'
        displayOutputMessages('error', infoTip)
        displayOutputMessages('warning', infoTip)
        displayOutputMessages('info', infoTip)
        fieldName = 'dimmingProgressionSteps'
        displayDimmingProgressionOptionComplete(fieldName)
        displayDimmingProgressionOptionIncomplete(fieldName)
        if(!settings['dimmingProgressionSteps']) displayOutputMessages('info', 'It uses a geometric progression. For instance, with 8 steps, pressing the brighten button would go from 1%, 2, 4, 7, 14, 27, 52, and 100%. Minimum 2. Maximum 99.')
        if(settings['dimmingProgressionSteps']) {
            multiplier = parent.getOptimalGeometricProgressionFactor(settings['dimmingProgressionSteps'], '', app.id)
            displayOutputMessages('info', 'With ' + settings['dimmingProgressionSteps'] + ' steps, brightnesses will be ' + parent.computeGeometricProgression(multiplier, settings['dimmingProgressionSteps'], false, app.id) + ' (in reverse order for dimming).')
        }
    }
}
def displayDimmingProgressionOptionComplete(fieldName){
    if(!settings[fieldName]) return

    dimmingSet = false
    for(int buttonNumber = 1; buttonNumber < buttonMap.size() + 1; buttonNumber++){
// Replace with actionMap type = 'dim'
            if(settings['button_' + buttonNumber] == 'brighten') dimmingSet = true
            if(settings['button_' + buttonNumber + '_brighten']) dimmingSet = true
            if(settings['button_' + buttonNumber] == 'dim') dimmingSet = true
            if(settings['button_' + buttonNumber + '_dim']) dimmingSet = true
    }
    if(!dimmingSet) return
    fieldTitle = 'Dimming steps:'

    displayTextField(fieldName, fieldTitle, 'number', false)
}
def displayDimmingProgressionOptionIncomplete(fieldName){
    if(settings[fieldName]) return
    dimmingSet = false
        for(int buttonNumber = 1; buttonNumber < buttonMap.size() + 1; buttonNumber++){
// Replace with actionMap type = 'dim'
            if(settings['button_' + buttonNumber] == 'brighten') dimmingSet = true
            if(settings['button_' + buttonNumber + '_brighten']) dimmingSet = true
            if(settings['button_' + buttonNumber] == 'dim') dimmingSet = true
            if(settings['button_' + buttonNumber + '_dim']) dimmingSet = true
        }
    if(!dimmingSet) return
    fieldTitle = 'Enter dimming steps (optional, default ' + parent.CONSTPushDimmingTotalSteps() + '):'
    displayTextField(fieldName, fieldTitle, 'number', false)
}

// Returns true if showing button (ie 2 button has not Middle button)
def checkIfShowButton(buttonNumber){
    if(buttonMap[buttonNumber - 1].'advanced' && !settings['advancedSetup']) return false
    return true
}

def checkDeviceConflict(firstDeviceMulti, secondDeviceMulti, firstAction, secondAction){
    if(!firstDeviceMulti) return
    if(!secondDeviceMulti) return
    // This should use action.type, rather than defining conflicts
    if(firstAction == 'on' && !['off', 'toggle'].contains(secondAction)) return
    if(firstAction == 'off' && !['on', 'toggle', 'resume', 'brighten', 'dim', 'brightness', 'colorTemperature', 'color', 'cycleColor'].contains(secondAction)) return
    if(firstAction == 'toggle' && !['off', 'on'].contains(secondAction)) return
    if(firstAction == 'dim' && !['brighten', 'off', 'resume', 'brightness'].contains(secondAction)) return
    if(firstAction == 'brighten' && !['dim', 'off', 'resume', 'brightness'].contains(secondAction)) return
    if(firstAction == 'resume' && !['dim', 'brighten', 'off'].contains(secondAction)) return
    if(firstAction == 'brightness' && !['off', 'dim', 'brighten'].contains(secondAction)) return
    if(firstAction == 'colorTemperature' && !['off', 'color', 'cycleColor'].contains(secondAction)) return
    if(firstAction == 'color' && !['off', 'colorTemperature', 'cycleColor'].contains(secondAction)) return
    if(firstAction == 'cycleColor' && !['off', 'colorTemperature', 'color'].contains(secondAction)) return
    returnValue = false
    firstDeviceMulti.each{firstDevice->
        secondDeviceMulti.each{secondDevice->
            if(firstDevice.id == secondDevice.id){
                returnValue = true
            }
        }
        if(returnValue) return returnValue
    }
    return returnValue
}

def compareDeviceLists(multiDevice1, multiDevice2){
    multiDevice1?.any{first->
        multiDevice2?.any{second->
            if(first.id == second.id) return true
        }
    }
}

// Returns an ordered map of actions per button
def setActionsPerButton(buttonNumber, fieldValue = false, unique = false){
    fieldOptions = [:]
    fieldOptions = setActionsPerButtonPreset(fieldOptions, fieldValue)
    //fieldOptions = setActionsPerButtonDefault(fieldOptions, fieldValue, buttonNumber)
    fieldOptions = setActionsPerButtonType(fieldOptions, fieldValue, buttonNumber)
    fieldOptions = setActionsPerButtonOther(fieldOptions, fieldValue, buttonNumber)

    if(!settings['advancedSetup']) {        // Remove any already picked
        for(int i = 1; i < buttonMap.size() + 1; i++){
            if(i != buttonNumber){
                actionMap.each{it->
                    if(settings['button_' + i] == it.'action') fieldOptions.remove(it.'action')
                }
            }
        }
    }
    return fieldOptions
}
// Return actionMap line of what it's set to
def setActionsPerButtonPreset(fieldOptions, fieldValue){
    if(!fieldValue) return
    actionMap.find{it->      // 1) What fieldValue is
        if(it.'action' == fieldValue) {
            fieldOptions[it.'action'] = it.'actionText'.capitalize()
        }
    }
    return fieldOptions
}

def setActionsPerButtonType(fieldOptions, fieldValue, buttonNumber){
    if(!fieldOptions) fieldOptions = [:]
    actionMap.findAll{it->      // 3) Correct "type"
        if(it.'type' == buttonMap[buttonNumber - 1].'type') {
            if(setActionsPerButtonProcess(fieldOptions, it, fieldValue)) fieldOptions[it.action] = it.'actionText'.capitalize()
        }
    }
    return fieldOptions
}
def setActionsPerButtonOther(fieldOptions, fieldValue, buttonNumber){
    actionMap.findAll{it->      // 4) The rest
        if(it.'type' != buttonMap[buttonNumber - 1]['type']) {
            if(setActionsPerButtonProcess(fieldOptions, it, fieldValue)) fieldOptions[it.action] = it.'actionText'.capitalize()
        }
    }
    return fieldOptions
}
def setActionsPerButtonProcess(fieldOptions, actionMapLine, fieldValue){
    if(!actionMapLine) return
    if(actionMapLine?.'advanced' && !advancedSetup) return
    if(actionMapLine.'action' == fieldValue) return

    return true
}

def checkAnyDeviceSet(){
    for(int buttonNumber = 1; buttonNumber < buttonMap.size() + 1; buttonNumber++){
        if(!checkIfShowButton(buttonNumber)) continue
        for(int actionNumber = 0; actionNumber < actionMap.size(); actionNumber++){
            if(settings['button_' + buttonNumber] == actionMap[actionNumber].'action' && settings['outputDevice'].size() == 1) return true
            if(settings['button_' + buttonNumber + '_' + actionMap[actionNumber].'action']) return true
        }
    }
    return false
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

def resetDevices(){
        for(int buttonNumber = 1; buttonNumber < buttonMap.size() + 1; buttonNumber++){
            if(!checkIfShowButton(buttonNumber)) continue
            actionMap.each{actionMapItem->
                buttonAction = actionMapItem.'action'

                if(!settings['outputDevice']) return

                app.removeSetting('button_' + buttonNumber + '_' + buttonAction)

                if(settings['customActionsSetup'] == 'actions'){        // With actions only, if only one control device, set to control device; otherwise, use id
                    if(settings['button_' + buttonNumber] != actionMapItem.'action') app.removeSetting('buttonId_' + buttonNumber + '_' + buttonAction)
                    if(settings['button_' + buttonNumber] == actionMapItem.'action' && settings['outputDevice'].size() == 1){
                        app.updateSetting('button_' + buttonNumber + '_' + buttonAction, [type: "capability.switch", value: settings['outputDevice']])
                    }
                    if(settings['button_' + buttonNumber] == actionMapItem.'action' && settings['outputDevice'].size() > 1){
                        setOutputDeviceById('buttonId_' + buttonNumber + '_' + buttonAction, 'button_' + buttonNumber + '_' + buttonAction,'switch')
                    }
                }

                if(settings['customActionsSetup'] == 'actionsAndDevices'){        // With actions and devices, set to id
                    app.removeSetting('button_' + buttonNumber)
                    if(!settings['buttonId_' + buttonNumber + '_' + buttonAction]) app.removeSetting( 'button_' + buttonNumber + '_' + buttonAction)
                    setOutputDeviceById('buttonId_' + buttonNumber + '_' + buttonAction, 'button_' + buttonNumber + '_' + buttonAction,'switch')
                }
            }
        }
}

def buildButtonMap(){
    return [['fullName':'flip 90°', 'shortName':'flip90', 'type':'on', 'eventType':'push', 'advanced':false],
            ['fullName':'flip 180°', 'shortName':'flip180', 'type':'on', 'eventType':'push', 'advanced':false],
            ['fullName':'rotate clockwise', 'shortName':'clockwise', 'type':'dim', 'eventType':'released', 'advanced':false],
            ['fullName':'rotate counter-clockwise', 'shortName':'counterClockwise', 'type':'dim', 'eventType':'held', 'advanced':false],
            ['fullName':'shake', 'shortName':'shake', 'type':'on', 'eventType':'doubleTapped', 'advanced':true]]
}

def getActionFromButtonNumber(buttonNumber){
    def returnValue
    actionMap.find{it->
        if(it.'defaultButton' == buttonNumber) returnValue = it
    }
    return returnValue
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

def getAppType(){
    return 'cube'
}

def installed() {
    putLog(new Exception(), 'trace', 'Installed')
    app.updateLabel(parent.appendChildAppTitle(app.getLabel(), 'MagicCube'))
    initialize()
}

// This need to remove appid from all the allEvents amp too
def uninstalled() {
    unschedule()
    parent.clearTableByAppId(getAppType(), app.id, app.label)
    parent.updateChildAppDevices([], app.id)
}

def updated() {
    putLog(new Exception(), 'trace', 'Updated')
    app.updateLabel(parent.appendChildAppTitle(app.getLabel(), 'MagicCube'))
    initialize()
}

def initialize() {
    putLog(new Exception(), 'trace', '^ initialize ^')
    thisAppType = getAppType()

    setEnvironmentActive()
    processDates()
    setScheduleTime()
    setScheduleProcessDates()
    parent.updateChildAppDevices(settings['outputDevice'], app.id)
    subscribeDevices()

    dimValue = parent.CONSTPushDimmingTotalSteps()  // Is dimValue needed?
    if(settings['dimmingProgressionSteps']) dimValue = settings['dimmingProgressionSteps']
    atomicState.dimmingProgressionFactor = parent.getOptimalGeometricProgressionFactor(dimValue, '', app.id)
    putLog(new Exception(), 'trace', '¬ initialize ¬')
}

def buttonEvent(evt){
    putLog(new Exception(), 'info', '^')
    thisAppType = getAppType()

    // kkossev's driver sends side up as value for all events, but to be safe...
    def priorSide = 0
    if(parent.convertToInteger(evt.value)) priorSide = parent.getCubeSide(evt.device.id, evt.id, evt.value, app.id)

    if(!getEnvironmentActive()) {
        putLog(new Exception(),'trace', 'Environment conditions not met, exiting')
        return
    }
    getScheduleTime()
    if(!parent.checkNowBetweenTimes(ttime['start']['time'], ttime['stop']['time'], app.label)) {
        putLog(new Exception(),'trace', 'Not within scheduled time, exiting')
        return
    }

    buttonMap = buildButtonMap()
    buttonNumber = convertDriver(evt, priorSide)
    if(buttonNumber == false) return

    def logMessage = ''
    buildActionMap(thisAppType).each{switchAction ->
        device = settings['button_' + buttonNumber + '_' + switchAction.'action']
        if(!device) return

        def fullMap = getActionMaps(switchAction.'action', buttonNumber)
        def changes = []
        
        // On/Off is also handled within device loop as toggle or dim/brighten; this is early return for most common actions
        if(switchAction.'action' in ['on', 'off']) {
            def switches = []
            device.each{singleDevice ->
                switches += [device: singleDevice, state: switchAction.'action']
                logMessage += singleDevice.label + ' = ' + switchAction.'action'
            }
            parent.setDevicesMulti(switches, thisAppType, app.id, true, app.label)
            return
       }

        device.each{singleDevice->
            def stateValue = null
            if(!settings['button_' + buttonNumber + '_' + switchAction.'action']) return
            def brightenMap = getPushBrightenMap(singleDevice, switchAction.'action', buttonNumber,) // Don't combine these into a function (as with getActionMaps) because needs to turn on if brightenMap
            def cycleColorMap = getCycleColorMap(singleDevice, switchAction.'action', buttonNumber,)
            def stepMap = parent.combineMaps(brightenMap, cycleColorMap, fullMap, '', '', app.label)
            dstateValue = performToggle(singleDevice, switchAction.'action')
            if(brightenMap) stateValue = 'on'
            changes << [device: singleDevice, state: stateValue, levels: stepMap]
            if(stepMap) logMessage += singleDevice.label + ' = ' + stepMap.toString()
        }
        def actionDim = false
        if(switchAction.'action' == 'dim' && pushType == 'hold') actionDim = true
        if(switchAction.'action' == 'brighten' && pushType == 'hold') actionDim = true
        if(switchAction.'action' == 'resume') parent.resumeDeviceScheduleMulti(device, thisAppType, app.label)
        if(switchAction.'action' != 'resume') parent.setDevicesMulti(changes, thisAppType, app.id, false, app.label)

        if(fullMap){
            if(logMessage) logMessage += ', '
            logMessage += fullMap
        }
    }
    if(logMessage) putLog(new Exception(), 'info', pushType.capitalize() + ' button ' + buttonNumber + ' of ' + evt.device + '. Applying the following changes: ' + logMessage.join(', '))
    putLog(new Exception(), 'info', '¬')
}

//def storeCubeSide(singleDevice, priorSide){
//    parent.storeCubeSide(singleDevice.id, priorSide, app.id)
//}

// Sets atomicState.buttonNumber to string of action
// Currently converts from kkossev's T1 driver to match veeceeoh's Aqara Mi driver
// Is there a way to determine which driver is used?
// (0) 90flip
// (1) 180flip
// (2) clockwise
// (3) counterclockwise
// (4) shake
def convertDriver(evt, priorSide){
// cubeActions = ['shake', 'flip90', 'flip180', 'slide', 'knock', 'clockwise', 'counterClockwise'] // Need to put this in the UI, should be state variable
    if(!priorSide) {
        putLog(new Exception(), 'warn', 'Prior button not known. If this is not the first run of the app, this indicates a problem.')
        return false
    }

    if(evt.value.isNumber()) eventValue = parent.convertToInteger(evt.value)
    if(evt.name == 'pushed'){
        if(eventValue == 1 && priorSide == 6) return 2
        if(eventValue == 2 && priorSide == 5) return 2
        if(eventValue == 3 && priorSide == 4) return 2
        if(eventValue == 4 && priorSide == 3) return 2
        if(eventValue == 5 && priorSide == 2) return 2
        if(eventValue == 6 && priorSide == 1) return 2
        if(eventValue != priorSide) return 1
    }
    for(int buttonNumber = 1; buttonNumber < buttonMap.size() + 1; buttonNumber++){
        if(evt.name == buttonMap[buttonNumber - 1].'eventType') return buttonNumber
    }
    return false
}

def getActionMaps(switchAction, buttonNumber){
    brightnessMap = getLevelMap(switchAction, 'brightness', buttonNumber)
    colorMap = getColorMap(switchAction, buttonNumber)
    def colorTemperatureMap = null
    if(!colorMap) colorTemperatureMap = getLevelMap(switchAction, 'colorTemperature', buttonNumber)
    if(!brightnessMap && !colorTemperatureMap && !colorMap) return
    return parent.combineMaps(colorMap, brightnessMap, colorTemperatureMap, '', '', app.label)
}
def getLevelMap(switchAction, levelType, buttonNumber){
    if(switchAction != levelType) return
    if(!settings['button_' + buttonNumber + '_' + levelType]) return
	level = settings['button_' + buttonNumber + '_' + levelType + '_level']
    if(!level) return
    return [(levelType):level]
}
def getColorMap(switchAction, buttonNumber){
    if(switchAction != 'color') return
    if(!settings['button_' + buttonNumber + '_color']) return
    if(!settings['button_' + buttonNumber + '_color_code']) return
    def colorMap = [:]
    def hueLevel = getHueFromHex(settings['button_' + buttonNumber + '_color_code'])
    def saturationLevel = getSatFromHex(settings['button_' + buttonNumber + '_color_code'])
    if(hueLevel) colorMap['hue'] = hueLevel
    if(saturationLevel) colorMap['saturation'] = saturationLevel
    if(!colorMap) return
    return colorMap
}
def getHueFromHex(colorHex){
    if(!colorHex) return
    colorRgb = hubitat.helper.ColorUtils.hexToRGB(colorHex)
    colorHsv = hubitat.helper.ColorUtils.rgbToHSV(colorRgb)
    def returnValue = Math.round(colorHsv[0] * 3.6)
    if(!returnValue) returnValue = 1
    return returnValue
}
def getSatFromHex(colorHex){
    if(!colorHex) return
    colorRgb = hubitat.helper.ColorUtils.hexToRGB(colorHex)
    colorHsv = hubitat.helper.ColorUtils.rgbToHSV(colorRgb)
    return Math.round(colorHsv[1])
}

def getBrightenMap(singleDevice, switchAction, buttonNumber){
    if(switchAction  != 'brighten' && switchAction != 'dim') return
    if(!settings['button_' + buttonNumber + '_brighten'] && !settings['button_' + buttonNumber + '_dim']) return
    brightenLevel = parent._getNextLevelDimmable(singleDevice, switchAction, settings['dimmingProgressionSteps'], 'push', app.label)
    if(!brightenLevel) return
    return [brightness:brightenLevel]
}

// This is fucked up - returning map, and merging maps
// SHould just merge it here?
def getCycleColorMap(singleDevice, switchAction, buttonNumber){
    if(switchAction != 'cycleColor') return
    if(!settings['button_' + buttonNumber + '_cycleColor_count']) return
    nextColor = getCycleColorValue(singleDevice, buttonNumber)
    if(!nextColor) return
    def hueMap = [hue:nextColor]
    def satMap = [saturation:100]
    return parent.combineMaps(hueMap, satMap, '', '', '', app.label)
}
def getCycleColorValue(singleDevice, buttonNumber){
    if(!singleDevice) return
    def colorCount = settings['button_' + buttonNumber + '_cycleColor_count']
    if(!colorCount) return
    def stepAmount = 360 / colorCount
    def currentColor = parent.getCurrentLevelFromTable(singleDevice.id, 'hue', app.label)
    def nextIndex = 1
    if(currentColor) nextIndex = (Math.round(currentColor / stepAmount) as Integer) + 1   // Snap to nearest slot, then advance
    nextIndex = nextIndex % colorCount   // Wrap back to 0 after the last color
    def hue = Math.round(nextIndex * stepAmount) as Integer
    if(hue < 1) hue = 1
    return hue
}

def refreshScheduleTime(){        // Entry point for the nightly job (a scheduled call starts with no thisAppType)
    thisAppType = getAppType()
    setScheduleTime()
}

def subscribeDevices(){
    unsubscribe()
    subscribe(inputDevice, "pushed", buttonEvent)
    subscribe(inputDevice, "doubleTapped", buttonEvent)
    subscribe(inputDevice, "released", buttonEvent)
    subscribe(inputDevice, "held", buttonEvent)
    subscribe(location, 'mode', setEnvironmentActive)
    subscribe(settings['ifPersonHome'], 'presence', setEnvironmentActive)
    subscribe(settings['ifPersonNotHome'], 'presence', setEnvironmentActive)
    subscribe(settings['outputDevice'], 'switch', handleStateChange)
    //subscribe(location, 'systemStart', handleSystemBoot)
    //subscribe(location, 'timeZone', handleTimezone)
    return
}
// Needs to capture level changes too
def handleStateChange(event){
    if(event.value != 'on' && event.value != 'off') return 'off'
    if(checkOwnEvent(event, 'state', event.value)) return
    parent.updateTableCapturedState(event.device, event.value, thisAppType, app.id, app.label)
}
// Return true if event is from action of any app
def checkOwnEvent(event, levelType, eventValue){
    if(event.type == 'physical') return false      // Someone operated the device itself
    return parent.checkPriorEvent(event.device.id, levelType, eventValue, app.id, app.label)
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
    def complete = 'complete'
    if(!app.label) complete = 'incomplete'
    fieldTitle = thisAppType.capitalize() + ' name:'
    if(complete == 'incomplete') fieldTitle = 'Set name for this ' + thisAppType + ' setup:'
    
    def labelWidth = 0
    def fieldWidth = 12
    if(complete == 'complete') labelWidth = 2
    if(complete == 'complete') fieldWidth = 12 - labelWidth
    displayOutputMessages('label', fieldTitle, labelWidth)
    
    label title: '', required: false, width: fieldWidth, submitOnChange:true
    
    if(complete == 'incomplete') displayOutputMessages('info', 'Name this ' + thisAppType + ' setup. Each ' + thisAppType + ' setup must have a unique name.')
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
    complete = 'complete'
    if(settings[fieldName]) complete = 'incomplete'

    def fieldTitle = ['Showing advanced setup.', '']
    if(complete == 'complete') fieldTitle = ['Keeping it simple.', 'Click to show advanced setup.']
    
    displayBoolField(fieldName, fieldTitle[0], fieldTitle[1], false)
}

// End Advanced
// Begin Input Device

def displayInputDeviceOption(){
    if(!app.label) return
    if(thisAppType == 'schedule') return
    if(thisAppType == 'sensor' && !sensorMapEntry) return
    
    def fieldName = 'inputDevice'
    def complete = 'complete'
    if(!settings[fieldName]) complete = 'incomplete'

    fieldTitle = getInputDeviceOptionTitle(fieldName, complete)
    
    def messageText = ''
    if(thisAppType == 'pico') messageText = 'Select which Lutron Caseta(s) and/or Pico(s) to setup. You can select multiple devices, but all should have the same number of buttons, and they will all do the same thing(s).'
    if(thisAppType == 'cube') messageText = 'Select which Lutron Caseta(s) and/or Pico(s) to setup, but they will all do the same thing(s).'
    if(complete == 'incomplete') displayOutputMessages('info', messageText)
    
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
        if(complete == 'complete'){
            fieldTitle = 'Sensor:'
            if(settings[fieldName].size() > 1) fieldTitle = 'Sensors:'
        }
    }
    if(thisAppType == 'pico'){
        fieldTitle = 'Select button device(s) to setup:'
        if(complete == 'complete'){
            fieldTitle = 'Pico:'
            if(settings[fieldName].size() > 1) fieldTitle = 'Pico controllers:'
        }
    }
    if(thisAppType == 'cube'){
        fieldTitle = 'Select MagicCube(s) to setup:'
        if(complete == 'complete'){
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
    
    def complete = 'complete'
    if(!settings[fieldName]) complete = 'incomplete'

    def fieldTitle = 'Select all device(s) to control with the ' + thisAppType + ':'
    if(complete == 'incomplete'){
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

    def complete = 'complete'
    if(!settings['startTimeType'] || !settings['stopTimeType']) complete = 'incomplete'

    def hidden = true
    if(complete == 'incomplete') hidden = false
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
    
    def complete = 'complete'
    if(!settings[startType + fieldName.capitalize()]) complete = 'incomplete'
    
    replaceText = startType
    if(startType == 'stop') replaceText += 'p'
    def labelText = ''
    if(startType == 'start' && (!ttime['start']['valid'] || !settings['startTimeType'])) labelText = ''
    if(!ttime[startType]['valid']) labelText = 'Schedule ' + startType

    def fieldTitle = replaceText.capitalize() + 'ing time:'
    if(complete == 'incomplete'){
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
    def complete = 'complete'
    if(!settings[startType + fieldName.capitalize()]) complete = 'incomplete'
    
    def fieldTitle = 'At, before or after ' + settings[startType + 'TimeType'] + ' (' + getSunriseTime(settings[startType + 'TimeType']) + ')'
    fieldTitle = addFieldName(fieldTitle, startType + fieldName.capitalize())

    def messageText = ''
    if(complete == 'incomplete') messageText = 'Select whether scheduling starts exactly at ' + settings[startType + 'TimeType'] + ' (currently ' + getSunriseTime(settings[startType + 'TimeType']) + '). To allow entering minutes prior to or after ' + settings[startType + 'TimeType'] + ', select "Before ' + settings[startType + 'TimeType'] + '" or "After ' + settings[startType + 'TimeType'] + '". Required.'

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
    
    def complete = 'complete'
    if(!settings[fieldName]) complete = 'incomplete'

    sectionTitle = 'Click to select with what Mode (Optional)'
    
    fieldTitle = 'Only with Mode:'
    if(complete == 'incomplete') fieldTitle = 'Only when the Mode is:'

    if(settings[fieldName]) sectionTitle = '<b>Only with Mode: ' + settings[fieldName] + '</b>'

    def messageText = ''
    if(complete == 'incomplete') messageText = 'This will limit the ' + thisAppType + ' from being active to only when Hubitat\'s Mode is as selected. If the Mode changes while the ' + thisAppType + ' is running, the ' + thisAppType + ' will inactivate. You can create another ' + thisAppType + ' "app" to do something else for other Modes.'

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

    def complete = 'complete'
    if(settings['days'] || settings['includeDates'] || settings['excludeDates']) complete = 'incomplete'
    hidden = true
    
    processDates(true)
    def warningText = parent.getDateProcessingErrors(app.label)
    if(warningText) hidden = false

    def sectionTitle = 'Click to set days/dates (optional)'
    if(complete == 'complete'){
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
                                    
def getTypeOptionWidth(startType){
    if(!settings[startType + 'TimeType']) return 12
    if(startType == 'stop' && settings[startType + 'TimeType'] == 'none') return 12
    if(settings[startType + 'TimeSunType'] && settings[startType + 'TimeSunType'] != 'at') return 4
    return 6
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

def getSunriseTime(startType, sunOffset = 0, sunriseType = 'at'){
    if(startType == 'sunrise' && sunriseType == 'before' && sunOffset) return new Date(parent.getSunrise((sunOffset * -1), app.label)).format('hh:mm a', location.timeZone)
    if(startType == 'sunrise' && sunriseType == 'after' && sunOffset) return new Date(parent.getSunrise(sunOffset, app.label)).format('hh:mm a', location.timeZone)
    if(startType == 'sunset' && sunriseType == 'before' && sunOffset) return new Date(parent.getSunset((sunOffset * -1), app.label)).format('hh:mm a', location.timeZone)
    if(startType == 'sunset' && sunriseType == 'after' && sunOffset) return new Date(parent.getSunset(sunOffset, app.label)).format('hh:mm a', location.timeZone)
    if(startType == 'sunrise' && sunriseType == 'at') return new Date(parent.getSunrise(0, app.label)).format('hh:mm a', location.timeZone)
    if(startType == 'sunset' && sunriseType == 'at') return new Date(parent.getSunset(0, app.label)).format('hh:mm a', location.timeZone)  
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
