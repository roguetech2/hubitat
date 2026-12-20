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
*  Name: Master - Pico
*  Source: https://github.com/roguetech2/hubitat/edit/master/Master%20-%20Pico.groovy
*  Version: 0.6.3.1
*
***********************************************************************************************************************/

// To-do: Change "Push" to pushed, and "Hold" to held
// To-do: Add double-push
// To-do: Add Held + Released ?
// To-do: Add locks (and change device type selection to multi)
// TO-DO: Allow selecting rooms??
// TO-DO: Add support for Hubitat Package Manager? https://community.hubitat.com/t/beta-hubitat-package-manager/38016

definition(
    name: 'Master - Pico',
    namespace: 'master',
    author: 'roguetech',
    description: 'Pico and Caseta switches',
    parent: 'master:Master',
    category: 'Convenience',
    importUrl: 'https://raw.githubusercontent.com/roguetech2/hubitat/master/Master%20-%20Pico.groovy',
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
def getLogLevel(){
    return 3
}

preferences {
    if(!settings) settings = [:]

    thisAppType = 'pico'
    thisDescription = 'Pico'        // Used with schedule, people, ifMode
    thisDescriptionPlural = 'Picos'

    numberOfButtons = getButtonNumbers()
    showButtons = getShowButtons()
    buttonMap = buildButtonMap()
    actionMap = buildActionMap(thisAppType)
    resetDevices()

    ttime = [:]		//Complete is all fields entered, valid is complete with all fields valid, time is actual time
    ttime['start'] = [:]
    ttime['stop'] = [:]
    ttime['start']['valid'] = checkTimeValid('start')
    ttime['start']['dateTime'] = getBaseTime('start')
    ttime['stop']['valid'] = checkTimeValid('stop')
    ttime['stop']['dateTime'] = getBaseTime('stop')

    anyErrors = checkAnyErrors()
    install = formComplete()
    
    page(name: 'setup', install: install, uninstall: true){
        if(!app.label){
            section(){
                displayNameOption()
            }
        }
      
        if(app.label){
            setUILinks()
            // Sometimes UI doesn refresh with controller
            // getDeviceList and controllerOptionProcessParentDeviceList should be called after resetDevices, but
            // Hubitat is a stupid piece of shit that arbitrarily does not allow calling parent prior to page.
            allDeviceOptions = parent.getDeviceList()
            inputDeviceOptions = inputDeviceOptionProcessParentDeviceList('pushableButton')
            
            if(allDeviceOptions && !inputDeviceOptions) {
                section(){
                    displayError('You don\'t have any Caseta or Pico devices selected in the Master app. Update the device selection in the Master app to include Caseta(s)/Pico(s).')
                    displayInfo('Caseta/Pico devices are identified by having a "pushableButton" setting, and 2, 4 or 5 buttons. If you have a Caseta/Picos installed, check the device status page.') 
                }
            }
            section(){
                displayNameOption()
                displayInputDeviceOption()
                displayAdvancedOption()
                displayOutputDeviceOption()
                displayCustomActionsOption()
            }
            displayAutoMappingMessage()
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
    if(!numberOfButtons) return false
    if(!outputDevice) return false
    if(!checkAnyDeviceSet()) return false

    if(!ttime['start']['valid']) return false
    if(!ttime['stop']['valid']) return false

    if(!validateColor()) return false

    if(compareDeviceLists(settings['ifPersonHome'], settings['ifPersonNotHome'])) return false

    if(!validateDimmingSteps(settings['pushDimmingProgressionSteps'])) return false
    if(!validateDimmingSteps(settings['heldDimmingProgressionSteps'])) return false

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
    anyErrors = false
    fieldOptions = [:]
    actionMap.each{it->
        fieldOptions[it.'action'] = it.'actionText'
    }
    for(int buttonNumber = 1; buttonNumber < buttonMap.size() + 1; buttonNumber++){
        if(!showButtons.contains(buttonNumber)) continue
        
        actionMap.each{actionMapItem->
        //actionMap.any{it->
            if(!anyErrors) anyErrors = displayCustomizeActionsAndDevicesErrors(buttonNumber, fieldOptions, actionMapItem.'action', 'push')
            if(!anyErrors) anyErrors = displayCustomizeActionsAndDevicesErrors(buttonNumber, fieldOptions, actionMapItem.'action', 'hold')
        }
        if(anyErrors) break
    }
    return anyErrors
}

def inputDeviceOptionProcessParentDeviceListMatch(singleDevice){
    if(!singleDevice.currentValue('numberOfButtons')) return false
    if(singleDevice.currentValue('numberOfButtons') == 2) return true
    if(singleDevice.currentValue('numberOfButtons') == 4) return true
    if(singleDevice.currentValue('numberOfButtons') == 5) return true
}

def displayCustomActionsOption(){
    if(!settings['inputDevice']) return
    if(!settings['outputDevice']) return
    if(!numberOfButtons) {
        if(!state.hubitatBug) displayWarning('Please refresh the page. It failed to auto-refresh due to a known bug in Hubitat.')
        if(state.hubitatBug) displayWarning('Turns out, something is wrong with ' + settings['inputDevice'] + '.')
        state.hubitatBug = true
        return
    }
    state.remove('hubitatBug')
    if(anyErrors) return
    fieldName = 'customActionsSetup'
    options = ['automap':'Automap actions','actions':'Assign action and devices to each button','actionsAndDevices':'Customize actions and devices for each button']
    if(settings['outputDevice'].size() == 1 && settings[fieldName] != 'actionsAndDevices') options = ['automap':'Automap actions','actions':'Assign action and devices to each button']
    displayCustomActionsOptionComplete(fieldName, options)
    displayCustomActionsOptionIncomplete(fieldName, options)
    devicesText = 'device'
    if(settings['outputDevice'].size() > 1) devicesText = 'devices'
    if(settings['customActionsSetup'] == 'automap') displayInfo('This option will automap what each button does (click "Automapped buttons" below for details), and will be applied to the ' + devicesText + ' selected.')
    if(settings['customActionsSetup'] == 'actions' && settings['outputDevice'].size() == 1) displayInfo('This option allows setting what each button does.')
    if(settings['customActionsSetup'] == 'actions' && settings['outputDevice'].size() > 1) displayInfo('This option allows setting what each button does, then assign ' + devicesText + ' to it.')
    if(settings['customActionsSetup'] == 'actionsAndDevices') displayInfo('This option allows setting what each button does, and which devices for each button/action.')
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

def displayAutoMappingMessage(){
    if(!settings['inputDevice']) return
    if(!numberOfButtons) return
    if(settings['customActionsSetup'] != 'automap') return
    if(!settings['outputDevice']) return
    
    sectionTitle = '<b>Automapped buttons</b>'
    if(setHold) sectionTitle = '<b>Automapped buttons for Push and Hold</b>'
    
    section(hideable: true, hidden: true, sectionTitle + expandText) {
        pushAutoMappingText = ''
        holdAutoMappingText = ''
        displayInfo('To change these, select "Assign actions to each button" as Selection Type.')

        for(int buttonNumber = 1; buttonNumber < buttonMap.size() + 1; buttonNumber++) {
            if(!showButtons.contains(buttonNumber)) continue

            actionMapItem = getActionFromButtonNumber(buttonNumber)
            if(buttonNumber != 1) pushAutoMappingText += '<br>'
// Need to add devices on initialize
            //app.updateSetting('button_' + buttonNumber + '_push',['type':'text','value':actionMapItem['action']])        // Set the button; uses stupid Hubitat way to access the settings dictionary
            if(!setHold) pushAutoMappingText += ' ' + buttonMap[buttonNumber - 1]['fullName'].capitalize() + ' &nbsp; :: &nbsp; ' + actionMapItem['descriptionActive']
            if(setHold) {
                pushAutoMappingText += ' Push ' + buttonMap[buttonNumber - 1]['fullName'].capitalize() + ' &nbsp; :: &nbsp; ' + actionMapItem['descriptionActive']
                if(buttonNumber != 1) holdAutoMappingText += '<br>'
                holdAutoMappingText += ' Long pushing ' + buttonMap[buttonNumber - 1]['fullName'].capitalize() + ' &nbsp; :: &nbsp; ' + actionMapItem['descriptionActive']
            }
        }
        paragraph '<div style="background-color:GhostWhite">' + pushAutoMappingText + '</div><p><div style="background-color:GhostWhite">' + holdAutoMappingText + '</div>'
        displaySetHoldOption()
        if(!settings['advancedSetup']) displayInfo('Select Advanced Setup for more options.')
    }
}

def displayDefineActions(){
    if(settings['customActionsSetup'] != 'actions') return
    if(!settings['inputDevice']) return
    if(!settings['outputDevice']) return
    if(!numberOfButtons) return
    section(hideable: true, hidden: false, 'Button actions: ' + getDefineActionsSectionTitle('push')) {
        if(settings['outputDevice'].size() > 1){
            warningValue = getDefineActionsWarningValue('push')
            if(warningValue) displayWarning('Select the device(s) for ' + warningValue + '.')
            if(!checkAnyDeviceSet()) {
                if(!warningValue) {
                    displayInfo('If you want assign different actions to individual buttons, select "Customize actions and devices for each button" as Selection Type.')
                    displayInfo('Select the button action, then select device(s).')
                }
            }
        }
        for(int buttonNumber = 1; buttonNumber < buttonMap.size() + 1; buttonNumber++){
            if(!showButtons.contains(buttonNumber)) continue
            if(!settings['button_' + buttonNumber + '_push']) continue
            if(settings['button_' + buttonNumber + '_push'] != 'color' && settings['button_' + buttonNumber + '_push'] != 'cycleColor') {
                app.removeSetting('button_' + buttonNumber + '_push_color')
                app.removeSetting('button_' + buttonNumber + '_push_cycleColor_count')
                continue
            }
            if(settings['button_' + buttonNumber + '_push'] == 'color' && !settings['button_' + buttonNumber + '_push_color_code']) infoText = 'Use the color picker to select what color. Note that the brightness value will not be used, only hue and saturation. (Default red.)'
            if(settings['button_' + buttonNumber + '_push'] == 'cycleColor' && !settings['button_' + buttonNumber + '_push_cycleColor_count']) infoText = 'Enter the number of colors to cycle through (default is 6 for primary and secondary colors). Note that saturation will be 100%, and brightness based on defaults.'
            if(infoText){
                displayInfo(infoText)
                break
            }
        }
        for(int buttonNumber = 1; buttonNumber < buttonMap.size() + 1; buttonNumber++){
            if(!showButtons.contains(buttonNumber)) continue
            displayDefineActionsButton(buttonNumber,'push')
        }
        if(!setHold) displaySetHoldOption()
        if(!settings['advancedSetup']) displayInfo('Select Advanced Setup for more options.')
    }
    if(setHold){
        section(hideable: true, hidden: false, getDefineActionsSectionTitle('hold')) {
            for(int buttonNumber = 1; buttonNumber < buttonMap.size() + 1; buttonNumber++){
                if(!showButtons.contains(buttonNumber)) continue
                displayDefineActionsButton(buttonNumber, 'hold')
            }
            displaySetHoldOption()
            if(!settings['advancedSetup']) displayInfo('Select Advanced Setup for more options.')
        }
    }
}
def getDefineActionsWarningValue(pushType){
    def returnValue
    for(int buttonNumber = 1; buttonNumber < buttonMap.size() + 1; buttonNumber++){
        if(!showButtons.contains(buttonNumber)) continue
        if(returnValue) continue
        if(settings['button_' + buttonNumber + '_' + pushType] && !settings['button_' + buttonNumber + '_' + pushType + '_' + settings['button_' + buttonNumber + '_' + pushType]]){
            actionMap.find{it->
                if(it.'action' == settings['button_' + buttonNumber + '_' + pushType]){
                    returnValue = it.'description'
                }
            }
        }
    }
    return returnValue
}
def getDefineActionsSectionTitle(pushType){
    sectionTitle = ''
    for(int buttonNumber = 1; buttonNumber < buttonMap.size() + 1; buttonNumber++){
        if(!showButtons.contains(buttonNumber)) continue
        if(!settings['button_' + buttonNumber + '_' + pushType]) continue
        if(sectionTitle) sectionTitle += '\n'
        actionMap.find{it->
            if(it.'action' == settings['button_' + buttonNumber + '_' + pushType]) buttonActionDescription = it.'descriptionActive'
        }
        sectionTitle += buttonMap[buttonNumber - 1]['fullName'].capitalize() + ': ' + buttonActionDescription + ''
    }
    pushText = 'pushing'
    if(pushType == 'hold') pushText = 'pushing and holding'
    if(sectionTitle && setHold) sectionTitle = 'When ' + pushText + ':' + '\n\n' + sectionTitle + '\n' + expandText + ''
    if(!sectionTitle) sectionTitle = 'Select device(s) for each/any action:' + expandText
    return sectionTitle
}
def displayDefineActionsButton(buttonNumber, pushType){
    fieldName = 'button_' + buttonNumber + '_' + pushType
    fieldTitle = buttonMap[buttonNumber - 1]['fullName'].capitalize() + ' action:'
    fieldOptions = setActionsPerButton(buttonNumber, pushType, settings[fieldName], true)
    width = 12
    if(settings[fieldName] && settings[fieldName] == 'brightness') width = 11
    if(settings[fieldName] && settings[fieldName] == 'colorTemperature') width = 11
    if(settings[fieldName] && settings[fieldName] == 'color') width = 11
    if(settings[fieldName] && settings[fieldName] == 'cycleColor') width = 11
    displaySelectField(fieldName, fieldTitle, fieldOptions, false, false,'', width)
    displayBrightnessOption(buttonNumber,'brightness', pushType)
    displayColorTemperatureOption(buttonNumber,'colorTemperature', pushType)
    displayColorOption(buttonNumber,'color', pushType)
    displayCycleColorOption(buttonNumber,'cycleColor', pushType)
    displayDefineActionsDevice(buttonNumber, fieldOptions, pushType) 
}
def displayDefineActionsDevice(buttonNumber, fieldOptions, pushType){
    buttonAction = settings['button_' + buttonNumber + '_' + pushType]
    if(!buttonAction) return
    actionMap.find{it->
        if(it.'action' == buttonAction) fieldText = it.'description'
    }
    if(settings['outputDevice'].size() == 1) {
        app.updateSetting('button_' + buttonNumber + '_' + pushType + '_' + buttonAction,['type':'capability.switch','value':settings['outputDevice']])        // Set the button; uses stupid Hubitat way to access the settings dictionary
        return
    }
    fieldName = 'buttonId_' + buttonNumber + '_' + pushType + '_' + buttonAction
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
    if(!numberOfButtons) return
    
    displayCustomizeActionsAndDevicesSections('push')
    displayCustomizeActionsAndDevicesSections('hold')

    section(){
        displaySetHoldOption()
    }
}
def displayCustomizeActionsAndDevicesSections(pushType) {
    if(pushType == 'hold' && !setHold) return
    def setErrors = ''

    if(setHold){
        section(){
            if(pushType == 'push') paragraph('<b>Push:</b>')
            if(pushType == 'hold') paragraph('<b>Push and hold:</b>')
        }
    }
    for(int buttonNumber = 1; buttonNumber < buttonMap.size() + 1; buttonNumber++){
        if(!showButtons.contains(buttonNumber)) continue
        sectionLabel = ''
        fieldOptions = setActionsPerButton(buttonNumber, pushType)
        hidden = true
        actionMap.each{actionMapItem->
            if(settings['button_' + buttonNumber + '_' + pushType + '_' + actionMapItem.'action']) {
                if(sectionLabel) sectionLabel += '\n'
                sectionLabel += '  ' + actionMapItem.'descriptionActive'
                if(actionMapItem.'action' == 'brightness' && settings['button_' + buttonNumber + '_' + pushType + '_brightness_level']) sectionLabel += ' to ' + settings['button_' + buttonNumber + '_' + pushType + '_brightness_level'] + '%'
                if(actionMapItem.'action' == 'colorTemperature' && settings['button_' + buttonNumber + '_' + pushType + '_colorTemperature_level']) sectionLabel += ' to ' + settings['button_' + buttonNumber + '_' + pushType + '_colorTemperature_level'] + 'K'
                sectionLabel += ' ' + settings['button_' + buttonNumber + '_' + pushType + '_' + actionMapItem.'action']
                
                setErrors = displayCustomizeActionsAndDevicesErrors(buttonNumber, fieldOptions, actionMapItem.'action', pushType)
                if(setErrors) hidden = false
                
                if(actionMapItem.'action' == 'brightness' && !settings['button_' + buttonNumber + '_' + pushType + '_brightness_level']) hidden = false
                if(actionMapItem.'action' == 'colorTemperature' && !settings['button_' + buttonNumber + '_' + pushType + '_colorTemperature_level']) hidden = false
                if(actionMapItem.'action' == 'color' && !settings['button_' + buttonNumber + '_' + pushType + '_color_code']) hidden = false
                if(actionMapItem.'action' == 'cycleColor' && !settings['button_' + buttonNumber + '_' + pushType + '_cycleColor_count']) hidden = false
            }
        }
        if(sectionLabel) sectionLabel = '\n' + sectionLabel
        sectionLabel = buttonMap[buttonNumber - 1].'fullName'.capitalize() + expandText + sectionLabel
        section(hideable: true, hidden: hidden, sectionLabel) {
            displayCustomizeActionsAndDevicesButtons(buttonNumber, fieldOptions, pushType)
            if(!settings['advancedSetup']) displayInfo('Select Advanced Setup for more options.')
        }
    }
}
def displayCustomizeActionsAndDevicesButtons(buttonNumber, fieldOptions, pushType) {
    outputDeviceFullList = [:]
    settings['outputDevice'].each{singleDevice->
        outputDeviceFullList.put([singleDevice.'id', getDeviceName(singleDevice)])
    }
    outputDeviceFullList = outputDeviceFullList.sort()        // If deviceOptions customized per field (removing contradictory ones, or moving selected to top), move to within displayDefineActionsAndDeviceField
    fieldOptions.eachWithIndex{fieldAction, fieldOptionNumber ->
        actionMap.each{actionMapItem->
            if(actionMapItem.'action' == fieldAction.key){
                displayDefineActionsAndDeviceField(buttonNumber, actionMapItem, pushType, outputDeviceFullList)
                if(anyErrors) displayError(displayCustomizeActionsAndDevicesErrors(buttonNumber, fieldOptions, fieldAction.key, pushType))
            }
        }
    }
}

def displayDefineActionsAndDeviceField(buttonNumber, actionLine, pushType, outputDeviceFullList){
    fieldName = 'buttonId_' + buttonNumber + '_' + pushType + '_' + actionLine.'action'
    fieldTitle = '<b>' + actionLine.'descriptionActive' + '</b>:'
    if(!settings[fieldName]) fieldTitle = actionLine.'description' + ' <font color="gray">(Select devices)</font>'
    
    width = 12
    if(settings[fieldName] && actionLine.'action' == 'brightness') width = 11
    if(settings[fieldName] && actionLine.'action' == 'colorTemperature') width = 11
    if(settings[fieldName] && actionLine.'action' == 'color') width = 11
    if(settings[fieldName] && actionLine.'action' == 'cycleColor') width = 11
    displaySelectField(fieldName, fieldTitle, outputDeviceFullList, true, false,'', width)

    displayBrightnessOption(buttonNumber, actionLine.'action', pushType)
    displayColorTemperatureOption(buttonNumber, actionLine.'action', pushType)
    displayColorOption(buttonNumber, actionLine.'action', pushType)
    displayCycleColorOption(buttonNumber, actionLine.'action', pushType)
}

def displayCustomizeActionsAndDevicesErrors(buttonNumber, fieldOptions, action, pushType){
    if(customActionsSetup == 'automap') return ''
    if(!fieldOptions) return ''
    firstActionNumber = fieldOptions.findIndexOf{it.key==action}
    if(firstActionNumber == 0) return ''
    firstDeviceName = 'button_' + buttonNumber + '_' + pushType + '_' + action
    if(!settings[firstDeviceName]) return ''
    errorMessage = ''
    fieldOptions.findAll{it->
        if(it.key == action) return ''
        secondDeviceName = 'button_' + buttonNumber + '_' + pushType + '_' + it.key
        if(checkDeviceConflict(settings[firstDeviceName], settings[secondDeviceName], action, it.key)) {
            if(errorMessage) errorMessage += '\n'
            errorMessage += 'Can\'t set the same device to both ' + action + ' and ' + it.key + ' with the same button.'        // This should use actionText; don't know how to get it from .key
        }
    }
    return errorMessage
}

def displayBrightnessOption(buttonNumber, buttonAction, pushType){
    if(buttonAction != 'brightness') return
    if(!settings['button_' + buttonNumber + '_' + pushType + '_brightness']) {
        app.removeSetting('button_' + buttonNumber + '_' + pushType + '_brightness_level')
        return
    }
    if(settings['button_' + buttonNumber + '_' + pushType + '_brightness_level'] == 0) app.removeSetting('button_' + buttonNumber + '_' + pushType + '_brightness_level')
                                                                                                            
    fieldSet = false
    if(settings['button_' + buttonNumber + '_' + pushType] == buttonAction) fieldSet = true
    if(settings['button_' + buttonNumber + '_' + pushType + '_' + buttonAction]) fieldSet = true
    if(fieldSet) input name: 'button_' + buttonNumber + '_' + pushType + '_brightness_level', type: 'number', title:'', width: 1, submitOnChange:true
    
    infoText = 'Specify brightness level (percentage).'
    if(fieldSet) {
        if(!settings['button_' + buttonNumber + '_' + pushType + '_brightness_level']) displayInfo(infoText)
        if(settings['button_' + buttonNumber + '_' + pushType + '_brightness_level'] == 0) displayInfo(infoText)
    }
}

def displayColorTemperatureOption(buttonNumber, buttonAction, pushType){
    if(buttonAction != 'colorTemperature') return
    if(!settings['button_' + buttonNumber + '_' + pushType + '_colorTemperature']) {
        app.removeSetting('button_' + buttonNumber + '_' + pushType + '_colorTemperature_level')
        return
    }
    if(settings['button_' + buttonNumber + '_' + pushType + '_colorTemperature_level'] == 0) app.removeSetting('button_' + buttonNumber + '_' + pushType + '_colorTemperature_level')
                                                                                                            
    fieldSet = false
    if(settings['button_' + buttonNumber + '_' + pushType] == buttonAction) fieldSet = true
    if(settings['button_' + buttonNumber + '_' + pushType + '_' + buttonAction]) fieldSet = true
    if(fieldSet) input name: 'button_' + buttonNumber + '_' + pushType + '_colorTemperature_level', type: 'number', title:'', width: 1, submitOnChange:true
    
    infoText = 'Specify color temperature level (' + parent.CONSTMinimumColorTemperature() + ' to ' + parent.CONSTMaximumColorTemperature() + ', lower is more yellow).'
    if(fieldSet) {
        if(!settings['button_' + buttonNumber + '_' + pushType + '_colorTemperature_level']) displayInfo(infoText)
        if(settings['button_' + buttonNumber + '_' + pushType + '_colorTemperature_level'] == 0) displayInfo(infoText)
    }
}

def displayColorOption(buttonNumber, buttonAction, pushType){
    if(buttonAction != 'color') return
    if(!settings['button_' + buttonNumber + '_' + pushType + '_color']) {
        app.removeSetting('button_' + buttonNumber + '_' + pushType + '_color_code')
        return
    }
    if(settings['button_' + buttonNumber + '_' + pushType + '_color_code'] == '#000000') app.removeSetting('button_' + buttonNumber + '_' + pushType + '_color_code')                                                                                                 
    fieldSet = false
    if(settings['button_' + buttonNumber + '_' + pushType] == buttonAction) fieldSet = true
    if(settings['button_' + buttonNumber + '_' + pushType + '_' + buttonAction]) fieldSet = true
    if(fieldSet) input name: 'button_' + buttonNumber + '_' + pushType + '_color_code', type: 'color', title:'', width: 1, submitOnChange:true
    infoText = 'Use the color picker. If you want a light to be set to a specific color whenever turned on, using scheduler is preferred. Note: If device is already set to color, it will toggle back to white.'
    if(fieldSet) {
        if(!settings['button_' + buttonNumber + '_' + pushType + '_color_code']) displayInfo(infoText)
        if(settings['button_' + buttonNumber + '_' + pushType + '_color_code'] == '#000000') displayInfo(infoText)
    }
}
def displayCycleColorOption(buttonNumber, buttonAction, pushType){
    if(buttonAction != 'cycleColor') return
    if(!settings['button_' + buttonNumber + '_' + pushType + '_cycleColor']) {
        app.removeSetting('button_' + buttonNumber + '_' + pushType + '_cycleColor_count')
        return
    }
    if(settings['button_' + buttonNumber + '_' + pushType + '_cycleColor_count'] == 0) app.removeSetting('button_' + buttonNumber + '_' + pushType + '_cycleColor_count')                                                                                                    
    fieldSet = false
    if(settings['button_' + buttonNumber + '_' + pushType] == buttonAction) fieldSet = true
    if(settings['button_' + buttonNumber + '_' + pushType + '_' + buttonAction]) fieldSet = true
    if(fieldSet) input name: 'button_' + buttonNumber + '_' + pushType + '_cycleColor_count', type: 'number', title:'', width: 1, submitOnChange:true
    infoText = 'Specify the number of colors (ie 3 for primary, 6 for secondary, 12 for tertiary, etc.).'
    if(fieldSet) {
        if(!settings['button_' + buttonNumber + '_' + pushType + '_cycleColor_count']) displayInfo(infoText)
        if(settings['button_' + buttonNumber + '_' + pushType + '_cycleColor_count'] == 0) displayInfo(infoText)
    }
}

def displaySetHoldOption(){
    if(!settings['inputDevice']) return
    if(!numberOfButtons) return
    if(!settings['advancedSetup'] && !settings['setHold']) return
    fieldName = 'setHold'
    holdAvailable = false
    settings['inputDevice'].any{singleDevice->
        holdAvailable = singleDevice.hasCapability('HoldableButton')
    }
    if(!holdAvailable) {
        if(settings['inputDevice'].size() == 1) displayInfo('The Pico ' + settings['inputDevice'] + ' does not appear to support Long Press. To set Long Press actions, change the device type from "Lutron Fast Pico."')
        if(settings['inputDevice'].size() > 1) displayInfo('The Picos do not appear to support Long Press. To set Long Press actions, change the device type from "Lutron Fast Pico."')
        return
    }
    displaySetHoldOptionEnabled(fieldName)
    displaySetHoldOptionDisabled(fieldName)
}
def displaySetHoldOptionEnabled(fieldName){
    if(!settings[fieldName]) return
    def fieldTitleTrue = 'Automapping Long Push to the same things. Click to disable.'
    def fieldTitleFalse
    if(customActionsSetup != 'automap') fieldTitleTrue = 'Click to not set Long Push options.'
    displayBoolField(fieldName, fieldTitleTrue, fieldTitleFalse, false, true)
}
def displaySetHoldOptionDisabled(fieldName){
    if(settings[fieldName]) return
    def fieldTitleTrue = 'Click to automap Long Push to the same things.'
    def fieldTitleFalse
    if(customActionsSetup != 'automap') fieldTitleTrue = 'Click to set Long Push options.'
    displayBoolField(fieldName, fieldTitleTrue, fieldTitleFalse, false, true)
}

def displayDimmingProgressionOption(){
    if(!settings['advancedSetup']) return
    if(!checkAnyDeviceSet()) return
    if(anyErrors) return
    dimmingSet = false
    if(customActionsSetup == 'automap') dimmingSet = true
    if(customActionsSetup == 'actions' || customActionsSetup == 'actionsAndDevices'){
        for(int buttonNumber = 1; buttonNumber < buttonMap.size() + 1; buttonNumber++){
            if(!showButtons.contains(buttonNumber)) continue
            
            if(settings['button_' + buttonNumber + '_push'] == 'brighten') dimmingSet = true
            if(settings['button_' + buttonNumber + '_push_brighten']) dimmingSet = true
            if(settings['button_' + buttonNumber + '_push'] == 'dim') dimmingSet = true
            if(settings['button_' + buttonNumber + '_push_dim']) dimmingSet = true
            if(settings['button_' + buttonNumber + '_hold'] == 'brighten') dimmingSet = true
            if(settings['button_' + buttonNumber + '_hold_brighten']) dimmingSet = true
            if(settings['button_' + buttonNumber + '_hold'] == 'dim') dimmingSet = true
            if(settings['button_' + buttonNumber + '_hold_dim']) dimmingSet = true
        }
    }
    if(!dimmingSet) return
    sectionTitle = ''
    if(settings['pushDimmingProgressionSteps']) sectionTitle = 'Push dimming steps: ' + settings['pushDimmingProgressionSteps']
    if(settings['heldDimmingProgressionSteps']) {
        if(sectionTitle) sectionTitle += '\n'
        sectionTitle += 'Push and hold dimming steps: '+ settings['heldDimmingProgressionSteps']
    }
    if(!sectionTitle) sectionTitle = 'Click to set dimming steps (Optional)'
    
    section(hideable: true, hidden: true, sectionTitle + expandText) {
        infoTip = 'Number of steps it takes to brighten (or dim) from 1 to 100%.'
        if(!settings['pushDimmingProgressionSteps'] && !settings['heldDimmingProgressionSteps']) infoTip = 'This is the number of button pushes it takes to brighten (or dim) from 1 to 100% brightness. Recommended between 8 and 15.'
        if(settings['pushDimmingProgressionSteps'] > 50 || settings['heldDimmingProgressionSteps'] > 50) displayError('Maximum dimming steps is 50.')
        if(settings['pushDimmingProgressionSteps'] > 25 || settings['heldDimmingProgressionSteps'] > 35) displayWarning('Really recommend a smaller number.')
        if((settings['pushDimmingProgressionSteps'] && settings['pushDimmingProgressionSteps'] < 2) || (settings['heldDimmingProgressionSteps'] && settings['heldDimmingProgressionSteps'] < 2)) displayError('Must be at least 2.')
        if((settings['pushDimmingProgressionSteps'] && settings['pushDimmingProgressionSteps'] < 3) || (settings['heldDimmingProgressionSteps'] && settings['heldDimmingProgressionSteps'] < 5)) displayWarning('Really recommend a larger number.')
        
        displayInfo(infoTip)
        fieldName = 'pushDimmingProgressionSteps'
        displayDimmingProgressionOptionComplete(fieldName, 'push')
        displayDimmingProgressionOptionIncomplete(fieldName, 'push')
        fieldName = 'heldDimmingProgressionSteps'
        displayDimmingProgressionOptionComplete(fieldName, 'hold')
        displayDimmingProgressionOptionIncomplete(fieldName, 'hold')
        if(!settings['pushDimmingProgressionSteps'] && settings['heldDimmingProgressionSteps']) displayInfo('It uses a geometric progression. For instance, with 8 steps, pressing the brighten button would go from 1%, 2, 4, 7, 14, 27, 52, and 100%. Minimum 2. Maximum 99.')
        if(settings['pushDimmingProgressionSteps']) {
            multiplier = parent.getOptimalGeometricProgressionFactor(settings['pushDimmingProgressionSteps'], 'push', app.label)
            displayInfo('With ' + settings['pushDimmingProgressionSteps'] + ' steps, brightnesses will be ' + parent.computeGeometricProgression(multiplier, settings['pushDimmingProgressionSteps'], false, app.label) + ' (in reverse order for dimming).')
        }
        if(settings['heldDimmingProgressionSteps'] && settings['pushDimmingProgressionSteps'] != settings['heldDimmingProgressionSteps']) {
            multiplier = parent.getOptimalGeometricProgressionFactor(settings['heldDimmingProgressionSteps'], 'hold', app.label)
            displayInfo('With ' + settings['heldDimmingProgressionSteps'] + ' steps, brightnesses will be ' + parent.computeGeometricProgression(multiplier, settings['heldDimmingProgressionSteps'], false, app.label) + ' (in reverse order for dimming).')
        }
    }
}
def displayDimmingProgressionOptionComplete(fieldName, pushType){
    if(!settings[fieldName]) return
    if(pushType == 'hold' && !setHold) return
    
    dimmingSet = false
    if(customActionsSetup == 'automap') dimmingSet = true
    if(customActionsSetup == 'actions' || customActionsSetup == 'actionsAndDevices'){
        for(int buttonNumber = 1; buttonNumber < buttonMap.size() + 1; buttonNumber++){
            if(settings['button_' + buttonNumber + '_push'] == 'brighten') dimmingSet = true
            if(settings['button_' + buttonNumber + '_push_brighten']) dimmingSet = true
            if(settings['button_' + buttonNumber + '_push'] == 'dim') dimmingSet = true
            if(settings['button_' + buttonNumber + '_push_dim']) dimmingSet = true
            if(settings['button_' + buttonNumber + '_hold'] == 'brighten') dimmingSet = true
            if(settings['button_' + buttonNumber + '_hold_brighten']) dimmingSet = true
            if(settings['button_' + buttonNumber + '_hold'] == 'dim') dimmingSet = true
            if(settings['button_' + buttonNumber + '_hold_dim']) dimmingSet = true
        }
    }
    if(!dimmingSet) return
    fieldTitle = 'Dimming steps for Push:'
    if(pushType == 'hold') fieldTitle = 'Dimming steps for Long Push:'

    displayTextField(fieldName, fieldTitle,'number', false)
}
def displayDimmingProgressionOptionIncomplete(fieldName, pushType){
    if(settings[fieldName]) return
    if(pushType == 'hold' && !setHold) return
    dimmingSet = false
    if(customActionsSetup == 'automap') dimmingSet = true
    if(customActionsSetup == 'actions' || customActionsSetup == 'actionsAndDevices'){
        for(int buttonNumber = 1; buttonNumber < buttonMap.size() + 1; buttonNumber++){
            if(settings['button_' + buttonNumber + '_push'] == 'brighten') dimmingSet = true
            if(settings['button_' + buttonNumber + '_push_brighten']) dimmingSet = true
            if(settings['button_' + buttonNumber + '_push'] == 'dim') dimmingSet = true
            if(settings['button_' + buttonNumber + '_push_dim']) dimmingSet = true
            if(settings['button_' + buttonNumber + '_hold'] == 'brighten') dimmingSet = true
            if(settings['button_' + buttonNumber + '_hold_brighten']) dimmingSet = true
            if(settings['button_' + buttonNumber + '_hold'] == 'dim') dimmingSet = true
            if(settings['button_' + buttonNumber + '_hold_dim']) dimmingSet = true
        }
    }
    if(!dimmingSet) return
    fieldTitle = 'Enter dimming steps for Push (optional, default ' + parent.CONSTPushDimmingTotalSteps() + '):'
    if(pushType == 'hold') fieldTitle = 'Enter dimming steps for Long Push (optional, default ' + parent.CONSTHoldDimmingTotalSteps() + '):'
    displayTextField(fieldName, fieldTitle,'number', false)
// Need to figure out how to display this for either Push or Hold, not both
}

// Returns list of available buttons
def getShowButtons(number){
    returnValue = []
    if(numberOfButtons == 2){
        returnValue << 1
        returnValue << 5
    }
    if(numberOfButtons == 4){
        returnValue << 1
        returnValue << 2
        returnValue << 4
        returnValue << 5
    }
    if(numberOfButtons == 5){
        returnValue << 1
        returnValue << 2
        returnValue << 3
        returnValue << 4
        returnValue << 5
    }
    return returnValue
}
                                     
def getButtonNumbers(){
    if(!settings['inputDevice']) return
    def number = 1
    settings['inputDevice'].each{singleDevice->
        if(singleDevice.currentValue('numberOfButtons')) {
            if(singleDevice.currentValue('numberOfButtons').toInteger() > number) number = singleDevice.currentValue('numberOfButtons').toInteger()
        }
    }
    if(number == 1) number = 5
    
    return number
}

def checkDefineActionButNoDevice(){
    for(int buttonNumber = 1; buttonNumber < buttonMap.size() + 1; buttonNumber++){
        if(settings['button_' + buttonNumber + '_push']){
            if(!settings['button_' + buttonNumber + '_push_' + settings['button_' + buttonNumber + '_push']]) return settings['button_' + buttonNumber + '_push']
        }
        if(settings['button_' + buttonNumber + '_hold']){
            if(!settings['button_' + buttonNumber + '_hold_' + settings['button_' + buttonNumber + '_hold']]) return settings['button_' + buttonNumber + '_hold']
        }
    }
    return false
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
def setActionsPerButton(buttonNumber, pushType, fieldValue = false, unique = false){
    fieldOptions = [:]
    fieldOptions = setActionsPerButtonPreset(fieldOptions, fieldValue)
    fieldOptions = setActionsPerButtonDefault(fieldOptions, fieldValue, pushType, buttonNumber)
    fieldOptions = setActionsPerButtonType(fieldOptions, fieldValue, pushType, buttonNumber)
    fieldOptions = setActionsPerButtonOther(fieldOptions, fieldValue, pushType, buttonNumber)
    
    if(!settings['advancedSetup']) {        // Remove any already picked
        for(int i = 1; i < buttonMap.size() + 1; i++){
            if(i != buttonNumber){
                actionMap.each{it->
                    if(settings['button_' + i + '_' + pushType] == it.'action') fieldOptions.remove(it.'action')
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
def setActionsPerButtonDefault(fieldOptions, fieldValue, pushType, buttonNumber){
    if(!fieldOptions) fieldOptions = [:]
    it = getActionFromButtonNumber(buttonNumber)      // 2) Default
    if(setActionsPerButtonProcess(fieldOptions, it, fieldValue, pushType, buttonNumber)) fieldOptions[it.action] = it.'actionText'.capitalize()
    return fieldOptions
}
def setActionsPerButtonType(fieldOptions, fieldValue, pushType, buttonNumber){
    if(!fieldOptions) fieldOptions = [:]
    actionMap.findAll{it->      // 3) Correct "type"
        if(it.'type' == buttonMap[buttonNumber - 1].'type') {
            if(setActionsPerButtonProcess(fieldOptions, it, fieldValue, pushType, buttonNumber)) fieldOptions[it.action] = it.'actionText'.capitalize()
        }
    }
    return fieldOptions
}
def setActionsPerButtonOther(fieldOptions, fieldValue, pushType, buttonNumber){
    actionMap.findAll{it->      // 4) The rest
        if(it.'type' != buttonMap[buttonNumber - 1]['type'] && it.'defaultButton' != buttonNumber) {
            if(setActionsPerButtonProcess(fieldOptions, it, fieldValue, pushType, buttonNumber)) fieldOptions[it.action] = it.'actionText'.capitalize()
        }
    }
    return fieldOptions
}
// Returns false if not showing action option
def setActionsPerButtonProcess(fieldOptions, actionMapLine, fieldValue, pushType, buttonNumber){
    if(!actionMapLine) return
    if(actionMapLine?.'advanced' && !advancedSetup){
        if(!settings['buttonId_' + buttonNumber + '_' + pushType + '_' + actionMapLine.'action'] || fieldValue) return
    }
    if(actionMapLine.'actionText' == fieldValue) return

    return true
}

def checkAnyDeviceSet(){
    if(customActionsSetup == 'automap') return true

    for(int pushActionLoop = 0; pushActionLoop < 2; pushActionLoop++){        // Repeat for push/hold
        pushType = 'push'
        if(pushActionLoop == 1) pushType = 'hold'
        for(int buttonNumber = 1; buttonNumber < buttonMap.size() + 1; buttonNumber++){
            if(!showButtons.contains(buttonNumber)) continue
            for(int actionNumber = 0; actionNumber < actionMap.size(); actionNumber++){
                if(settings['button_' + buttonNumber + '_' + pushType] == actionMap[actionNumber].'action' && settings['outputDevice'].size() == 1) return true
                if(settings['button_' + buttonNumber + '_' + pushType + '_' + actionMap[actionNumber].'action']) return true
            }
        }
    }
    return false
}

def resetInputDevices(deviceName){
    if(!deviceName) return
    setInputDeviceById(deviceName + 'Id', deviceName,'pushableButton')
}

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
    for(int pushActionLoop = 0; pushActionLoop < 2; pushActionLoop++){        // Repeat for push/hold
        pushType = 'push'
        if(pushActionLoop == 1) pushType = 'hold'
        for(int buttonNumber = 1; buttonNumber < buttonMap.size() + 1; buttonNumber++){
            if(!showButtons.contains(buttonNumber)) continue
            actionMap.each{actionMapItem->
                buttonAction = actionMapItem.'action'

                if(!settings['outputDevice']) return
                
                if(customActionsSetup == 'automap'){        // With automap, set default action button to control device
                    app.removeSetting('buttonId_' + buttonNumber + '_' + pushType + '_' + buttonAction)
                    app.removeSetting('button_' + buttonNumber + '_' + pushType + '_' + buttonAction)
                    app.removeSetting('button_' + buttonNumber + '_' + pushType)
                    if(actionMapItem.'defaultButton' == buttonNumber && (setHold || pushType == 'push')){
                        app.updateSetting('buttonId_' + buttonNumber + '_' + pushType + '_' + buttonAction, [type: "capability.switch", value: settings['outputDevice']])
                        app.updateSetting('button_' + buttonNumber + '_' + pushType + '_' + buttonAction, [type: "capability.switch", value: settings['outputDevice']])
                    }
                }
                
                if(settings['customActionsSetup'] == 'actions'){        // With actions only, if only one control device, set to control device; otherwise, use id
                    if(settings['button_' + buttonNumber + '_' + pushType] != actionMapItem.'action') app.removeSetting('buttonId_' + buttonNumber + '_' + pushType + '_' + buttonAction)
                    if(settings['button_' + buttonNumber + '_' + pushType] == actionMapItem.'action' && settings['outputDevice'].size() == 1){
                        app.updateSetting('button_' + buttonNumber + '_' + pushType + '_' + buttonAction, [type: "capability.switch", value: settings['outputDevice']])
                    }
                    if(settings['button_' + buttonNumber + '_' + pushType] == actionMapItem.'action' && settings['outputDevice'].size() > 1){
                        setOutputDeviceById('buttonId_' + buttonNumber + '_' + pushType + '_' + buttonAction, 'button_' + buttonNumber + '_' + pushType + '_' + buttonAction,'switch')
                    }
                }
                
                if(settings['customActionsSetup'] == 'actionsAndDevices'){        // With actions and devices, set to id
                    app.removeSetting('button_' + buttonNumber + '_' + pushType)
                    if(!settings['buttonId_' + buttonNumber + '_' + pushType + '_' + buttonAction]) app.removeSetting( 'button_' + buttonNumber + '_' + pushType + '_' + buttonAction)
                    setOutputDeviceById('buttonId_' + buttonNumber + '_' + pushType + '_' + buttonAction, 'button_' + buttonNumber + '_' + pushType + '_' + buttonAction,'switch')
                }
            }
        }
    }
}

def buildButtonMap(){
    return [['fullName':'top ("On") button', 'shortName':'top', 'type':'on'],
    ['fullName':'up button', 'shortName':'up', 'type':'dim'],
        ['fullName':'middle button', 'shortName':'middle', 'type':'on'],
        ['fullName':'down button', 'shortName':'down', 'type':'dim'],
        ['fullName':'bottom ("Off") button', 'shortName':'bottom', 'type':'on']]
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

def installed() {
    putLog(949,'trace', 'Installed')
    app.updateLabel(parent.appendChildAppTitle(app.getLabel(), 'Pico'))
    initialize()
}

def updated() {
    putLog(955,'trace','Updated')
    app.updateLabel(parent.appendChildAppTitle(app.getLabel(), 'Pico'))
    initialize()
}

def initialize() {
    putLog(961,'trace','^')
    thisAppType = 'pico'

    setEnvironmentActive()
    processDates()
    setScheduleTime()
    setScheduleProcessDates()
    subscribeDevices()

    putLog(970,'trace','¬')
}

def buttonPushed(evt){
    putLog(974,'info','^')
    thisAppType = 'pico'

    if(!getEnvironmentActive()) {
        putLog(978,'trace', 'Environment conditions not met, exiting')
        return
    }
// Need to schedule updating times for sunrise/set drift (etc)
// Used to have it, but may have removed the funtions?
    getScheduleTime()
    if(!parent.checkNowBetweenTimes(ttime['start']['time'], ttime['stop']['time'], app.label)) {
        putLog(985,'trace', 'Not within scheduled time, exiting')
        return
    }

    buttonNumber = assignButtonNumber(evt.device, evt.value)

    // Needs to be state since we're passing back and forth to parent for progressive dim and brightening
    pushType = evt.name
    if(pushType == 'pushed') pushType = 'push'
    if(pushType == 'held') pushType = 'hold'

    def logMessage = ''
    buildActionMap(thisAppType).each{switchAction ->
        device = settings['button_' + buttonNumber + '_' + pushType + '_' + switchAction.'action']
        if(!device) return
        
        def fullMap = [:]
        fullMap = getActionMaps(switchAction.'action', buttonNumber, pushType)
        parent.mergeMapToTableMulti(device, 'nonSchedule', fullMap, app.label)
        device.each{singleDevice->
            def brightenMap = ''
            def cycleColorMap = ''
            def deviceFullMap = ''
        	def stateValue = ''
            def toggleValue = ''
            brightenMap = getPushBrightenMap(singleDevice, switchAction.'action', buttonNumber, pushType) // Don't combine these into a function (as with getActionMaps) because needs to turn on if brightenMap
            cycleColorMap = getCycleColorMap(singleDevice, switchAction.'action', buttonNumber, pushType)	
            deviceFullMap = parent.combineMaps(brightenMap, cycleColorMap, '', '', '', app.label)
            if(brightenMap) stateValue = 'on'
            toggleValue = performToggle(singleDevice, switchAction.'action')
            if(toggleValue) stateValue = toggleValue

            parent.mergeMapToTableSingle(singleDevice, 'state', stateValue, app.label)
            parent.mergeMapToTableSingle(singleDevice, 'nonSchedule', deviceFullMap, app.label)
            if(stateValue || deviceFullMap) {
                if(logMessage) logMessage += ', '
                if(stateValue) logMessage += '[' + singleDevice + '] ' + stateValue
                if(deviceFullMap) logMessage += deviceFullMap.toString() + ' (' + singleDevice + ')'
            }
        }
        if(switchAction.'action' == 'resume') parent.resumeDeviceScheduleMulti(device, app.label)       //??? this function needs to be rewritten, I think
        if(pushType == 'hold') holdNextLevelMulti(device, switchAction.'action')
        parent.setDeviceMulti(device, thisAppType, app.id, app.label)
        if(fullMap){
            if(logMessage) logMessage += ', '
            logMessage += fullMap
        }
    }
    putLog(1033,'info', pushType.capitalize() + ' button ' + buttonNumber + ' of ' + evt.device)
    if(logMessage) putLog(1034, 'trace', 'Applying the following changes: ' + logMessage)
    putLog(1035, 'info', '¬')
}

def getActionMaps(switchAction, buttonNumber, pushType){
    brightnessMap = getLevelMap(switchAction, 'brightness', buttonNumber, pushType)
    colorMap = getColorMap(switchAction, buttonNumber, pushType)
    if(!colorMap) colorTemperatureMap = getLevelMap(switchAction, 'colorTemperature', buttonNumber, pushType)
    if(!brightnessMap && !colorTemperatureMap && !colorMap) return
    return parent.combineMaps(colorMap, brightnessMap, colorTemperatureMap, '', '', app.label)
}
def getLevelMap(switchAction, levelType, buttonNumber, pushType){
    if(switchAction != levelType) return
    if(!settings['button_' + buttonNumber + '_' + pushType + '_' + levelType]) return
	level = settings['button_' + buttonNumber + '_' + pushType + '_' + levelType + '_level']
    if(!level) return
    return [(levelType):level]
}
def getColorMap(switchAction, buttonNumber, pushType){
    if(switchAction != 'color') return
    if(!settings['button_' + buttonNumber + '_' + pushType + '_color']) return
    if(!settings['button_' + buttonNumber + '_' + pushType + '_color_code']) return
    def colorMap = [:]
    def hueLevel = getHueFromHex(settings['button_' + buttonNumber + '_' + pushType + '_color_code'])
    def saturationLevel = getSatFromHex(settings['button_' + buttonNumber + '_' + pushType + '_color_code'])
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
def getPushBrightenMap(singleDevice, switchAction, buttonNumber, pushType){
    if(switchAction  != 'brighten' && switchAction != 'dim') return
    if(!settings['button_' + buttonNumber + '_' + pushType + '_brighten'] && !settings['button_' + buttonNumber + '_' + pushType + '_dim']) return
    if(pushType != 'push') return
    brightenLevel = parent._getNextLevelDimmable(singleDevice, switchAction, settings['pushDimmingProgressionSteps'], pushType, app.label)
    if(!brightenLevel) return
    return [brightness:brightenLevel]
}
def getCycleColorMap(singleDevice, switchAction, buttonNumber, pushType){
    if(switchAction != 'cycleColor') return
    if(!settings['button_' + buttonNumber + '_' + pushType + '_cycleColor_count']) return
    nextColor = getCycleColorValue(singleDevice, buttonNumber, pushType)
    if(!nextColor) return
    def hueMap = [hue:nextColor]
    def satMap = [saturation:100]
    return parent.combineMaps(hueMap, satMap, '', '', '', app.label)
}
def getCycleColorValue(singleDevice, buttonNumber, pushType){
    if(!singleDevice) return
    colorCount = settings['button_' + buttonNumber + '_' + pushType + '_cycleColor_count']
    if(!colorCount) return
    colorCycleAmount = Math.round(360 / colorCount)
    currentColor = parent.getCurrentLevelFromTable(singleDevice.id, 'hue', app.label)
    setColor = 1
    if(currentColor) setColor = currentColor
    setColor += colorCycleAmount
    if(setColor > 360) setColor -= 360
    return setColor
}

// place holder until I can redo my pico setups to not throw an error
def buttonHeld(evt){
}

def buttonReleased(evt){
    buttonNumber = assignButtonNumber(evt.device, evt.value.toInteger())
    putLog(1114, 'trace', 'Button ' + buttonNumber + ' of ' + evt.device + ' released')
    unschedule('runSetProgressiveLevel')
}

def assignButtonNumber(singleDevice, originalButton){
    originalButton = originalButton.toInteger()
    def numberOfButtons = singleDevice.currentValue('numberOfButtons').toInteger()
    // Treat 2nd button of 2-button Pico as "off" (eg button 5)
    if(originalButton == 2 && numberOfButtons == 2) return 5
    if(originalButton == 4 && numberOfButtons == 4) return 5
    if(originalButton == 3 && numberOfButtons == 4) return 4
    return originalButton
}

// This is the schedule function that sets the level for progressive dimming
def runSetProgressiveLevel(parameters){
    def singleDevice = settings['outputDevice']?.find { it.id == parameters.deviceId.toString() }
    if(!singleDevice) return
    if(!getSetProgressiveLevelDevice(singleDevice, parameters.action)) {
        putLog(1133, 'trace', 'Function runSetProgressiveLevel returning (no matching device)')
        return
    }
    holdNextLevelSingle(singleDevice, parameters.action)
}

def getSetProgressiveLevelDevice(singleDevice, action){
    def brightness
    for(int i = 0; i < buildButtonMap().size(); i++) {
        if(action == 'dim'){
            settings['button_' + (i + 1) + '_hold_dim'].each{
                if (it.id == singleDevice.id) brightness = it
            }
        }
        if(action == 'brighten'){
            settings['button_' + (i + 1) + '_hold_brighten'].each{
                if (it.id == singleDevice.id) brightness = it
            }
        }
    }
    return brightness
}
// Has to be in child app for schedule
def holdNextLevelMulti(multiDevice, action){
    if(action != 'dim' && action != 'brighten') return

    multiDevice.each{singleDevice->
        holdNextLevelSingle(singleDevice, action)
    }
}

// Has to be in child app for schedule
def holdNextLevelSingle(singleDevice, action){
    if(!parent.checkIsDimmable(singleDevice, app.label)) return
    
    brightness = parent._getNextLevelDimmable(singleDevice, action, settings['heldDimmingProgressionSteps'], 'hold', app.label)
    if(!brightness) return
    brightnessMap = [brightness:brightness]
    parent.mergeMapToTableSingle(singleDevice, 'nonSchedule', brightnessMap, app.label)
    parent.setDeviceSingle(singleDevice, 'pico', app.id, app.label)

    if(brightness == 100 && action == 'brighten') return
    if(brightness == 1 && action == 'dim') return
    
    parameters = [deviceId: singleDevice.id, action: action]
    setScheduleEvent(parent.CONSTProgressiveDimmingDelayTimeMillis(), '', 'runSetProgressiveLevel', parameters, false)
}

def getDevices(){
    return settings['outputDevice']
}

def refreshScheduleTime(){        // Entry point for the nightly job (a scheduled call starts with no thisAppType)
    thisAppType = 'pico'
    setScheduleTime()
}

def subscribeDevices(){
    unsubscribe()
    subscribe(settings['inputDevice'], 'pushed', buttonPushed)
    subscribe(settings['inputDevice'], 'held', buttonPushed)
    subscribe(settings['inputDevice'], 'released', buttonReleased)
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
    putLog(2297, 'trace', 'Scheduled updating days, include dates and/or exclude dates for next year: ' + nextYearTimestamp)
}

// This needs to be removed and put in "common" functions
// parent call and call back to child is too much to do just this 
def setScheduleEvent(timeMillis = 0, timeValue = '', functionName, parameters, overwrite = false){
    // noPerformDisableCheck is reversed, so that null does not equal False
    // true = not check, False = check
    if(!timeMillis && !timeValue) {
        putLog(2306, 'error', 'Failed to set schedule for ' + functionName + '.)')
        return
    }
    if(!parameters) parameters = ''
    if(timeMillis && timeMillis < 0) {
        putLog(2311, 'warn', 'setScheduleEvent given negative timeMillis (' + functionName + ' timeMillis = ' + timeMillis + ')')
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
