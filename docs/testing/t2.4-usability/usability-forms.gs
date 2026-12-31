/**
 * T2.4 Usability test: builds the pre-test and post-test Google Forms and calculates the results.
 *
 * 1. Open https://script.google.com, New project, paste this whole file and save.
 * 2. Run createForms once. The log shows the links for testers and the links to edit.
 * 3. After the sessions, run calculateResults. The log shows the SUS score, the task success and the
 *    answers before and after.
 *
 * SUS: the 10 statements of the System Usability Scale (John Brooke, 1986), with "app" instead of "system".
 */

const TASKS = [
  'Task 1: Find a small room for RM500 or less',
  'Task 2: Find the public transport time and fare to the faculty',
  'Task 3: Send a request to the Host',
  'Task 4: Answer the housemate questions and open a match',
  'Task 5: Check a tenancy agreement and find a red flag',
];

const SUS = [
  'I think that I would like to use this app frequently.',
  'I found the app unnecessarily complex.',
  'I thought the app was easy to use.',
  'I think that I would need the support of a technical person to be able to use this app.',
  'I found the various functions in this app were well integrated.',
  'I thought there was too much inconsistency in this app.',
  'I would imagine that most people would learn to use this app very quickly.',
  'I found the app very cumbersome to use.',
  'I felt very confident using the app.',
  'I needed to learn a lot of things before I could get going with this app.',
];

/** Asked in both forms, so the answers before and after can be compared. */
const CONFIDENCE = [
  'find a room that fits my budget',
  'know the travel time and cost to my faculty before I choose a room',
  'find housemates who live like me',
  'notice a risky clause in a tenancy agreement',
];
const BEFORE = 'Today, I can easily ';
const AFTER = 'With Jiran, I could easily ';
const CODE = 'Tester code';

const ALONE = 'Completed without help';
const HELPED = 'Completed with help';
const FAILED = 'Not completed';
const EASE = 'How easy was it? ';
const OBSERVED = 'Result of ';
const REASONS = 'The reasons shown for a match were clear and made sense.';

function createForms() {
  const properties = PropertiesService.getScriptProperties();
  if (properties.getProperty('POST_FORM_ID')) {
    throw new Error('The forms exist already. Look for "Jiran: Pre-test" and "Jiran: Post-test" in Google Drive.');
  }
  const pre = createPreTestForm();
  const post = createPostTestForm();
  properties.setProperty('PRE_FORM_ID', pre.getId());
  properties.setProperty('POST_FORM_ID', post.getId());
  [['Pre-test', pre], ['Post-test', post]].forEach(([name, form]) => {
    Logger.log(name + ', link for testers: ' + form.getPublishedUrl());
    Logger.log(name + ', link to edit: ' + form.getEditUrl());
  });
}

function newForm(title, description) {
  const form = FormApp.create(title);
  form.setDescription(description);
  form.setCollectEmail(false);
  form.setProgressBar(true);
  form.setConfirmationMessage('Thank you. Your answers have been saved.');
  // Newer Google Forms start unpublished.
  if (form.supportsAdvancedResponderPermissions && form.supportsAdvancedResponderPermissions()) {
    form.setPublished(true);
  }
  return form;
}

function addCode(form) {
  form.addTextItem().setTitle(CODE).setRequired(true)
    .setHelpText('The team member gives you this, for example T1. Use the same code in both forms.');
}

function addConfidence(form, start) {
  CONFIDENCE.forEach((ability) => form.addScaleItem().setTitle(start + ability + '.').setBounds(1, 5)
    .setLabels('Strongly disagree', 'Strongly agree').setRequired(true));
}

/** Before the tester sees the app: consent, background and how they do these things today. */
function createPreTestForm() {
  const form = newForm('Jiran: Pre-test',
    'Thank you for helping us test Jiran, an Android app that helps UM students find a room and housemates. ' +
    'Please answer before you open the app. It takes about 3 minutes.');

  const consent = form.addMultipleChoiceItem().setTitle('Do you agree to take part?').setRequired(true)
    .setHelpText(
      'This is for the WIA2007 group project at Universiti Malaya. You fill in this form, try five tasks in the ' +
      'app and fill in a second form. We record your answers and whether you completed each task. We do not ask ' +
      'for your name, email or phone number. The answers are used only for the project report, the video and to ' +
      'improve the app. Taking part is voluntary and you can stop at any time.');

  const screeningPage = form.addPageBreakItem().setTitle('Who can take part');
  const student = form.addMultipleChoiceItem().setTitle('Which one describes you?').setRequired(true);

  const aboutPage = form.addPageBreakItem().setTitle('About you');
  addCode(form);
  form.addMultipleChoiceItem().setTitle('Year of study').setRequired(true)
    .setChoiceValues(['Year 1', 'Year 2', 'Year 3', 'Year 4 or above', 'Postgraduate']);
  form.addMultipleChoiceItem().setTitle('Where do you live now?').setRequired(true).setChoiceValues([
    'Off campus', 'Residential college on campus', 'With family', 'Looking for a place']);
  form.addMultipleChoiceItem().setTitle('Which phone do you use most?').setRequired(true)
    .setChoiceValues(['Android', 'iPhone', 'Other']);
  form.addMultipleChoiceItem().setTitle('Have you used Jiran before?').setRequired(true)
    .setChoiceValues(['Yes', 'No']);

  form.addPageBreakItem().setTitle('How you do it today');
  form.addMultipleChoiceItem().setTitle('Have you ever looked for a room or a housemate near UM?').setRequired(true)
    .setChoiceValues(['Yes', 'No']);
  form.addCheckboxItem().setTitle('Where did you look, or where would you look?').setRequired(true)
    .setChoiceValues(['Friends or seniors', 'Facebook', 'Telegram or WhatsApp groups', 'Property websites or apps',
      'Agents'])
    .showOtherOption(true);
  addConfidence(form, BEFORE);
  form.addParagraphTextItem().setTitle('What is the hardest part of finding a room or housemates?');
  form.addParagraphTextItem().setTitle('What do you expect an app like this to help you with?');

  // The choices can only point to a page once that page exists.
  consent.setChoices([
    consent.createChoice('Yes, I agree', screeningPage),
    consent.createChoice('No', FormApp.PageNavigationType.SUBMIT)]);
  student.setChoices([
    student.createChoice('I am a UM student and not on the Jiran team', aboutPage),
    student.createChoice('None of these', FormApp.PageNavigationType.SUBMIT)]);
  return form;
}

/** After the five tasks: ease of each task, SUS, the same abilities again and the team member's page. */
function createPostTestForm() {
  const form = newForm('Jiran: Post-test',
    'Please answer after you have tried the five tasks. It takes about 5 minutes. ' +
    'We are testing the app, not you, so there are no wrong answers. You can still stop at any time.');

  addCode(form);
  form.addPageBreakItem().setTitle('The five tasks')
    .setHelpText('Think about each task you just tried. 1 means very difficult and 7 means very easy.');
  TASKS.forEach((task) => form.addScaleItem().setTitle(EASE + task).setBounds(1, 7)
    .setLabels('Very difficult', 'Very easy').setRequired(true));

  form.addPageBreakItem().setTitle('The app as a whole')
    .setHelpText('Choose how much you agree. Go with your first feeling. If you are not sure, choose 3.');
  SUS.forEach((statement, i) => form.addScaleItem().setTitle((i + 1) + '. ' + statement).setBounds(1, 5)
    .setLabels('Strongly disagree', 'Strongly agree').setRequired(true));

  form.addPageBreakItem().setTitle('Your opinion');
  addConfidence(form, AFTER);
  form.addScaleItem().setTitle(REASONS).setBounds(1, 5)
    .setLabels('Strongly disagree', 'Strongly agree')
    .setHelpText('Skip this if you did not open a match.');
  form.addParagraphTextItem().setTitle('What was the most confusing or difficult part?');
  form.addParagraphTextItem().setTitle('What did you like most?');
  form.addParagraphTextItem().setTitle('If we could change one thing, what should it be?');
  form.addMultipleChoiceItem().setTitle('May we quote your comments without your name in our report and video?')
    .setChoiceValues(['Yes', 'No']).setRequired(true);

  form.addPageBreakItem().setTitle('For the team member')
    .setHelpText('Please hand the phone back now. The team member fills in this page from what they saw.');
  TASKS.forEach((task) => form.addMultipleChoiceItem().setTitle(OBSERVED + task)
    .setChoiceValues([ALONE, HELPED, FAILED]).setRequired(true));
  form.addParagraphTextItem().setTitle('Notes: where did the tester stop, go back or ask for help?')
    .setHelpText('No names or other personal details.');

  return form;
}

/** Reads both forms, leaves out unfinished answers and logs the numbers for the report. */
function calculateResults() {
  const properties = PropertiesService.getScriptProperties();
  const postId = properties.getProperty('POST_FORM_ID');
  if (!postId) { throw new Error('Run createForms first.'); }
  const results = summarise(readAnswers(postId));
  results.beforeAndAfter = compare(readAnswers(properties.getProperty('PRE_FORM_ID')), readAnswers(postId));
  Logger.log(JSON.stringify(results, null, 2));
  return results;
}

function readAnswers(formId) {
  return FormApp.openById(formId).getResponses().map((response) => {
    const byTitle = {};
    response.getItemResponses().forEach((item) => { byTitle[item.getItem().getTitle()] = item.getResponse(); });
    return byTitle;
  });
}

function mean(values) {
  return values.length === 0 ? null : Math.round(10 * values.reduce((a, b) => a + b, 0) / values.length) / 10;
}

/** Only testers with exactly one answer in each form under the same code count. */
function compare(preAnswers, postAnswers) {
  const code = (r) => String(r[CODE] || '').trim().toUpperCase();
  const once = (answers) => answers.filter((r) => code(r) && answers.filter((x) => code(x) === code(r)).length === 1);
  const pre = once(preAnswers);
  const pairs = once(postAnswers).map((after) => [pre.find((before) => code(before) === code(after)), after])
    .filter(([before]) => before);
  return {
    matchedTesters: pairs.length,
    meansOf5: CONFIDENCE.map((ability) => ({
      ability: ability,
      before: mean(pairs.map(([before]) => Number(before[BEFORE + ability + '.']))),
      after: mean(pairs.map(([, after]) => Number(after[AFTER + ability + '.']))),
    })),
  };
}

/** SUS: odd statements give (answer - 1), even ones (5 - answer); the sum times 2.5 is a score from 0 to 100. */
function susScore(answers) {
  return 2.5 * answers.reduce((sum, answer, i) => sum + (i % 2 === 0 ? answer - 1 : 5 - answer), 0);
}

function summarise(responses) {
  const complete = responses.filter((r) => SUS.every((statement, i) => r[(i + 1) + '. ' + statement])
    && TASKS.every((task) => r[OBSERVED + task]));
  if (complete.length === 0) { return { testers: 0 }; }
  const percent = (count, total) => Math.round(1000 * count / total) / 10;
  const count = (task, result) => complete.filter((r) => r[OBSERVED + task] === result).length;
  const sum = (result) => TASKS.reduce((total, task) => total + count(task, result), 0);
  const attempts = complete.length * TASKS.length;
  return {
    testers: complete.length,
    susMean: mean(complete.map((r) => susScore(SUS.map((s, i) => Number(r[(i + 1) + '. ' + s]))))),
    susTarget: 68,
    taskSuccessPercent: percent(sum(ALONE), attempts),
    taskSuccessTarget: 80,
    completedWithHelpPercent: percent(sum(HELPED), attempts),
    tasks: TASKS.map((task) => ({
      task: task,
      alone: count(task, ALONE),
      withHelp: count(task, HELPED),
      notCompleted: count(task, FAILED),
      easeMeanOf7: mean(complete.map((r) => Number(r[EASE + task]))),
    })),
    matchReasonsMeanOf5: mean(complete.filter((r) => r[REASONS]).map((r) => Number(r[REASONS]))),
  };
}
