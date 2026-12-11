function repeatingInputsMixin(mutatorContainer, mutatorInput, inputName, inputProvider, isProperInput = true, fieldNames = [], disableIfEmpty) {
    return {
        mutationToDom: function () {
            const mutation = document.createElement('mutation');
            mutation.setAttribute('inputs', this.inputCount_);
            return mutation;
        },

        domToMutation: function (xmlElement) {
            const inputCount = parseInt(xmlElement.getAttribute('inputs'), 10);
            this.inputCount_ = Number.isNaN(inputCount) ? 0 : Math.max(0, inputCount);
            this.updateShape_();
        },

        saveExtraState: function () {
            return { inputCount: this.inputCount_ };
        },

        loadExtraState: function (state) {
            const inputCount = parseInt(state.inputCount, 10);
            this.inputCount_ = Number.isNaN(inputCount) ? 0 : Math.max(0, inputCount);
            this.updateShape_();
        },

        decompose: function (workspace) {
            const containerBlock = workspace.newBlock(mutatorContainer);
            containerBlock.initSvg();
            let connection = containerBlock.getInput('STACK').connection;

            for (let i = 0; i < this.inputCount_; i++) {
                const inputBlock = workspace.newBlock(mutatorInput);
                inputBlock.initSvg();
                connection.connect(inputBlock.previousConnection);
                connection = inputBlock.nextConnection;
            }

            return containerBlock;
        },

        compose: function (containerBlock) {
            let inputBlock = containerBlock.getInputTargetBlock('STACK');
            const connections = [];
            const fieldValues = [];

            while (inputBlock && !inputBlock.isInsertionMarker()) {
                connections.push(inputBlock.valueConnection_);
                fieldValues.push(inputBlock.fieldValues_);
                inputBlock = inputBlock.nextConnection && inputBlock.nextConnection.targetBlock();
            }

            if (isProperInput) {
                for (let i = 0; i < this.inputCount_; i++) {
                    const input = this.getInput(inputName + i);
                    const connection = input && input.connection.targetConnection;
                    if (connection && connections.indexOf(connection) === -1) {
                        connection.disconnect();
                    }
                }
            }

            this.inputCount_ = connections.length;
            this.updateShape_();

            for (let i = 0; i < this.inputCount_; i++) {
                if (isProperInput && connections[i]) {
                    connections[i].reconnect(this, inputName + i);
                }

                if (fieldValues[i]) {
                    for (let j = 0; j < fieldNames.length; j++) {
                        const field = this.getField(fieldNames[j] + i);
                        if (field && fieldValues[i][j] != null) {
                            field.setValue(fieldValues[i][j]);
                        }
                    }
                }
            }
        },

        saveConnections: function (containerBlock) {
            let inputBlock = containerBlock.getInputTargetBlock('STACK');
            let i = 0;

            while (inputBlock) {
                if (!inputBlock.isInsertionMarker()) {
                    const input = this.getInput(inputName + i);
                    if (input) {
                        if (isProperInput) {
                            inputBlock.valueConnection_ = input.connection.targetConnection;
                        }
                        inputBlock.fieldValues_ = fieldNames.map((name) => this.getFieldValue(name + i));
                    }
                    i++;
                }
                inputBlock = inputBlock.getNextBlock();
            }
        },

        updateShape_: function () {
            if (!Number.isInteger(this.inputCount_) || this.inputCount_ < 0) {
                this.inputCount_ = 0;
            }

            this.handleEmptyInput_(disableIfEmpty);

            for (let i = 0; i < this.inputCount_; i++) {
                if (!this.getInput(inputName + i)) {
                    inputProvider(this, inputName, i);
                }
            }

            for (let i = this.inputCount_; this.getInput(inputName + i); i++) {
                this.removeInput(inputName + i);
            }
        },

        handleEmptyInput_: function (disableIfEmpty) {
            if (disableIfEmpty === undefined) {
                if (this.inputCount_ && this.getInput('EMPTY')) {
                    this.removeInput('EMPTY');
                } else if (!this.inputCount_ && !this.getInput('EMPTY')) {
                    this.appendDummyInput('EMPTY').appendField(translate('blockly.block.' + this.type + '.empty'));
                }
            } else if (disableIfEmpty) {
                this.setWarningText(this.inputCount_ ? null : translate('blockly.block.' + this.type + '.empty'));
                this.setDisabledReason(!this.inputCount_, 'empty_input');
            }
        }
    };
}

Blockly.Blocks['ra_code_mut_mutator_container'] = {
    init: function () {
        this.appendDummyInput().appendField(translate('blockly.block.ra_code_mut_mutator.container'));
        this.appendStatementInput('STACK');
        this.contextMenu = false;
        this.setColour('#a076af');
    }
};

Blockly.Blocks['ra_code_mut_mutator_input'] = {
    init: function () {
        this.appendDummyInput().appendField(translate('blockly.block.ra_code_mut_mutator.input'));
        this.setPreviousStatement(true);
        this.setNextStatement(true);
        this.contextMenu = false;
        this.fieldValues_ = [];
        this.setColour('#a076af');
    }
};

Blockly.Extensions.register('ra_custom_code_optional_next', function () {
    const nextInput = this.getInput('next');
    if (nextInput && nextInput.connection) {
        nextInput.connection.setShadowState({ type: 'ra_empty_code' });
    }
});

function raVariableBlocklyType(javaType) {
    const types = {
        actionresulttype: 'ActionResultType',
        blockstate: 'MCItemBlock',
        damagesource: 'DamageSource',
        direction: 'Direction',
        entity: 'Entity',
        itemstack: 'MCItem',
        logic: 'Boolean',
        boolean: 'Boolean',
        number: 'Number',
        int: 'Number',
        integer: 'Number',
        long: 'Number',
        float: 'Number',
        double: 'Number',
        string: 'String',
        vector: 'Vector'
    };
    return types[String(javaType || '').trim().toLowerCase()];
}

function raVariableIsInMainCode(block) {
    let rootBlock = block;
    while (rootBlock.getParent()) {
        rootBlock = rootBlock.getParent();
    }
    return rootBlock.type === 'event_trigger';
}

function registerRaVariableDeclarations(workspace) {
    if (!workspace || workspace.isFlyout || workspace.raVariableSyncInProgress ||
        (workspace.isDragging && workspace.isDragging())) {
        return;
    }

    workspace.raVariableSyncInProgress = true;
    try {
        const variableMap = workspace.getVariableMap();
        const blocks = workspace.getAllBlocks(false);
        const ownedNames = workspace.raVariableOwnedNames ||
            (workspace.raVariableOwnedNames = new Set());
        const activeNames = new Set();

        blocks.forEach(function (block) {
            if (block.type !== 'ra_variable') {
                return;
            }

            const name = String(block.getFieldValue('name') || '');
            const javaType = block.getFieldValue('var');
            const variableType = raVariableBlocklyType(javaType);
            let warning = null;
            const isInMainCode = raVariableIsInMainCode(block);

            block.setDisabledReason(!isInMainCode, 'ra_variable_outside_main_code');
            if (!isInMainCode) {
                warning = translate('blockly.block.ra_variable.connect_to_code');
            } else if (!/^[A-Za-z_$][A-Za-z0-9_$]*$/.test(name)) {
                warning = translate('blockly.block.ra_variable.invalid_name');
            } else if (name && !variableType) {
                warning = translate('blockly.block.ra_variable.unsupported_type');
            } else if (name && variableType) {
                activeNames.add(name);
                const variable = variableMap.getVariableById(name);
                if (variable && variable.type !== variableType) {
                    warning = translate('blockly.block.ra_variable.type_conflict');
                } else if (!variable) {
                    variableMap.createVariable(name, variableType, name);
                    ownedNames.add(name);
                }
            }

            block.setWarningText(warning, 'ra_variable_registration');
        });

        ownedNames.forEach(function (name) {
            if (activeNames.has(name)) {
                return;
            }
            const isReferenced = blocks.some(function (block) {
                return block.getFieldValue && block.getFieldValue('VAR') === 'local:' + name;
            });
            if (!isReferenced) {
                const variable = variableMap.getVariableById(name);
                if (variable) {
                    variableMap.deleteVariable(variable);
                }
                ownedNames.delete(name);
            }
        });
    } finally {
        workspace.raVariableSyncInProgress = false;
    }
}

Blockly.Extensions.register('ra_variable_register_local', function () {
    const workspace = this.workspace;
    if (!workspace || workspace.isFlyout) {
        return;
    }

    if (!workspace.raVariableSyncListenerInstalled) {
        workspace.raVariableSyncListenerInstalled = true;
        workspace.addChangeListener(function (event) {
            if (event.type === Blockly.Events.BLOCK_CREATE ||
                event.type === Blockly.Events.BLOCK_CHANGE ||
                event.type === Blockly.Events.BLOCK_MOVE ||
                event.type === Blockly.Events.BLOCK_DELETE) {
                registerRaVariableDeclarations(workspace);
            }
        });
    }

    registerRaVariableDeclarations(workspace);
});

Blockly.Extensions.registerMutator('ra_code_mut_mutator', repeatingInputsMixin(
    'ra_code_mut_mutator_container',
    'ra_code_mut_mutator_input',
    'entry',
    function (block, inputName, index) {
        block.appendValueInput(inputName + index).setAlign(Blockly.inputs.Align.RIGHT);
    }
), undefined, ['ra_code_mut_mutator_input']);
